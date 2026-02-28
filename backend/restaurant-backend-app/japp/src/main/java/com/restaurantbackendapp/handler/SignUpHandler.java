package com.restaurantbackendapp.handler;


import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.model.validator.SignUpValidator;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;


import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class SignUpHandler {

    private final ObjectMapper objectMapper;
    private final CognitoIdentityProviderClient cognito;
    private final DynamoDbClient dynamoDB;
    private final String USER_POOL_ID;
    private final String CLIENT_ID;
    private final String TABLE_PREFIX;

    // Production constructor
    public SignUpHandler() {
        this.objectMapper = new ObjectMapper();
        this.cognito = CognitoIdentityProviderClient.create();
        this.dynamoDB = DynamoDbClient.create();
        this.USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");
        this.CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
        this.TABLE_PREFIX = System.getenv("TABLE_PREFIX") != null
                ? System.getenv("TABLE_PREFIX") : "dev";
    }

    // Test constructor
    public SignUpHandler(CognitoIdentityProviderClient cognito,
                         DynamoDbClient dynamoDB,
                         String userPoolId,
                         String clientId,
                         String tablePrefix) {
        this.objectMapper = new ObjectMapper();
        this.cognito = cognito;
        this.dynamoDB = dynamoDB;
        this.USER_POOL_ID = userPoolId;
        this.CLIENT_ID = clientId;
        this.TABLE_PREFIX = tablePrefix;
    }

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        try {
            // Parse body
            context.getLogger().log("FULL REQUEST: " + request.toString());
            String bodyStr = (String) request.get("body");
            SignUpRequest body = objectMapper.readValue(bodyStr, SignUpRequest.class);
            context.getLogger().log("Parsed email: " + body.email);


            // Validate input
            SignUpValidator.validate(body);

            //Check user exist
            if (isExist(body.email))
            {
                throw UsernameExistsException.builder().message("Email address already exists").build();
            }

            // Register in Cognito
            cognito.signUp(
                    software.amazon.awssdk.services.cognitoidentityprovider.model
                            .SignUpRequest.builder()
                            .clientId(CLIENT_ID)
                            .username(body.email)
                            .password(body.password)
                            .userAttributes(
                                    AttributeType.builder()
                                            .name("email")
                                            .value(body.email)
                                            .build(),
                                    AttributeType.builder()
                                            .name("given_name")
                                            .value(body.firstName)
                                            .build(),
                                    AttributeType.builder()
                                            .name("family_name")
                                            .value(body.lastName)
                                            .build()

                            )
                            .build()
            );
            context.getLogger().log("Cognito signUp success");

            AttributeType emailVerified = AttributeType.builder()
                    .name("email_verified")
                    .value("true")
                    .build();

            AdminUpdateUserAttributesRequest requestUpdate = AdminUpdateUserAttributesRequest.builder()
                    .userPoolId(USER_POOL_ID)
                    .username(body.email)
                    .userAttributes(Arrays.asList(emailVerified))
                    .build();

            cognito.adminUpdateUserAttributes(requestUpdate);

            AdminConfirmSignUpRequest confirmRequest = AdminConfirmSignUpRequest.builder()
                    .userPoolId(USER_POOL_ID)
                    .username(body.email)
                    .build();
            cognito.adminConfirmSignUp(confirmRequest);

            //Check staff email
            Map <String, AttributeValue> attributeValue = new HashMap<>();
            attributeValue.put(":email", AttributeValue.builder().s(body.email).build());

            ScanRequest scanRequestWaiters = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-StaffEmailList")
                    .filterExpression("email = :email")
                    .expressionAttributeValues(attributeValue)
                    .build();

            ScanResponse staffResponse = dynamoDB.scan(scanRequestWaiters);

            String userRole;
            //Adding role in user-group-pole
            if(staffResponse.count() > 0){
                Map<String, AttributeValue> item = staffResponse.items().get(0);

                String roleValue = item.get("role") != null ? item.get("role").s() : null;

                String role = (roleValue == null || roleValue.isBlank())
                        ? "CUSTOMER"
                        : roleValue;

                String groupName = role.equals("ADMIN")? "ADMIN" : "WAITER";
                userRole = groupName;
                AdminAddUserToGroupRequest groupRequest = AdminAddUserToGroupRequest.builder()
                        .userPoolId(USER_POOL_ID)
                        .username(body.email)
                        .groupName(groupName)
                        .build();
                cognito.adminAddUserToGroup(groupRequest);

            }
            else {
                userRole = "CUSTOMER";
                AdminAddUserToGroupRequest groupRequest = AdminAddUserToGroupRequest.builder()
                        .userPoolId(USER_POOL_ID)
                        .username(body.email)
                        .groupName("CUSTOMER")
                        .build();
                cognito.adminAddUserToGroup(groupRequest);
            }

//          Save in DB with current user-data
            dynamoDB.putItem(
                    PutItemRequest.builder()
                            .tableName(TABLE_PREFIX + "-Users")
                            .item(DynamoDbMapper.userItem(
                                    body.email,
                                    body.email,
                                    body.firstName,
                                    body.lastName,
                                    userRole
                            ))
                            .build()
            );

            return response(201, "User registered successfully");

        } catch (IllegalArgumentException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return response(400, e.getMessage());
        } catch (UsernameExistsException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return response(409, e.getMessage());
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            System.out.println(e.getMessage());
            return response(500, "Internal server error");
        }
    }


    private Map<String, Object> response(int statusCode, String message) {
        String bodyJson = "{\"message\": \"" + message + "\"}";

        Map<String, Object> result = new HashMap<>();
        result.put("statusCode", statusCode);
        result.put("body", bodyJson);
        result.put("headers", Map.of(
                "Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*"
        ));
        return result;
    }

    private boolean isExist(String email){
        String tableName = TABLE_PREFIX + "-Users";
        System.out.println("Looking for table: " + tableName);
        Map <String, AttributeValue> attributeValue = new HashMap<>();
        attributeValue.put(":email", AttributeValue.builder().s(email).build());

        ScanRequest scanRequestGeneral = ScanRequest.builder()
                .tableName(TABLE_PREFIX + "-Users")
                .filterExpression("email = :email")
                .expressionAttributeValues(attributeValue)
                .build();

        ScanResponse generalResponse = dynamoDB.scan(scanRequestGeneral);

        return generalResponse.count() > 0;
    }
}