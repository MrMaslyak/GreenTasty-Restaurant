package com.restaurantbackendapp.handler.auth;


import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.di.annotation.CognitoClientId;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.di.annotation.UserPoolId;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.model.validator.SignUpValidator;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class SignUpHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final CognitoIdentityProviderClient cognito;
    private final DynamoDbClient dynamoDB;
    private final String USER_POOL_ID;
    private final String CLIENT_ID;
    private final String TABLE_PREFIX;

    // Initial header setup for CORS
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public SignUpHandler(
            @CognitoClientId String clientId,
            @UserPoolId String userPoolId,
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            CognitoIdentityProviderClient cognitoClient,
            DynamoDbClient dynamoDB
    ) {
        this.objectMapper = objectMapper;
        this.cognito = cognitoClient;
        this.dynamoDB = dynamoDB;
        this.USER_POOL_ID = userPoolId;
        this.CLIENT_ID = clientId;
        this.TABLE_PREFIX = tablePrefix;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/auth/sign-up";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            // Parse body
            context.getLogger().log("FULL REQUEST: " + request.toString());
            SignUpRequest body = objectMapper.readValue(request.getBody(), SignUpRequest.class);
            context.getLogger().log("Parsed email: " + body.email);


            // Validate input
            SignUpValidator.validate(body);

            //Check user exist
            if (isExist(body.email)) {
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
            Map<String, AttributeValue> attributeValue = new HashMap<>();
            attributeValue.put(":email", AttributeValue.builder().s(body.email).build());

            ScanRequest scanRequestWaiters = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-StaffEmailList")
                    .filterExpression("email = :email")
                    .expressionAttributeValues(attributeValue)
                    .build();

            ScanResponse staffResponse = dynamoDB.scan(scanRequestWaiters);

            String userRole;
            //Adding role in user-group-pole
            if (staffResponse.count() > 0) {
                Map<String, AttributeValue> item = staffResponse.items().get(0);

                String roleValue = item.get("role") != null ? item.get("role").s() : null;

                String role = (roleValue == null || roleValue.isBlank())
                        ? "WAITER"
                        : roleValue;

                String groupName = role.equals("ADMIN") ? "ADMIN" : "WAITER";
                userRole = groupName;
                AdminAddUserToGroupRequest groupRequest = AdminAddUserToGroupRequest.builder()
                        .userPoolId(USER_POOL_ID)
                        .username(body.email)
                        .groupName(groupName)
                        .build();
                cognito.adminAddUserToGroup(groupRequest);

            } else {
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

            return createSimpleResponse(201, Map.of("message", "User registered successfully"), objectMapper, HEADERS);

        } catch (IllegalArgumentException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (UnrecognizedPropertyException e){
            String unknownField = e.getPropertyName();
            String userMessage = String.format(
                    "Unknown field \"%s\" in the query. Allowed fields: %s.",
                    unknownField,
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("ERROR: " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HEADERS);
        }
        catch (UsernameExistsException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return createSimpleResponse(409, Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            System.out.println(e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private boolean isExist(String email) {
        String tableName = TABLE_PREFIX + "-Users";
        System.out.println("Looking for table: " + tableName);
        Map<String, AttributeValue> attributeValue = new HashMap<>();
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