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

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");
    private final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
    private final String TABLE_PREFIX = System.getenv("TABLE_PREFIX") != null
            ? System.getenv("TABLE_PREFIX") : "dev";
    private final SignUpValidator validator = new SignUpValidator();

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.create();
        DynamoDbClient dynamoDB = DynamoDbClient.create();

        try {
            // Parse body
            context.getLogger().log("FULL REQUEST: " + request.toString());
            String bodyStr = (String) request.get("body");
            SignUpRequest body = objectMapper.readValue(bodyStr, SignUpRequest.class);
            context.getLogger().log("Parsed email: " + body.email);


            // Validate input
            validator.validate(body);

            //Check user exist
            if (isExist(body.email, dynamoDB))
            {
                return response(409, "Email address already exists");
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
            AdminConfirmSignUpResponse response = cognito.adminConfirmSignUp(confirmRequest);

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
                String role = item.get("role").s();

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
            return response(400, e.getMessage());
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return response(500, "Internal server error");
        } finally {
            cognito.close();
            dynamoDB.close();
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

    private boolean isExist(String email, DynamoDbClient dynamoDB){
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