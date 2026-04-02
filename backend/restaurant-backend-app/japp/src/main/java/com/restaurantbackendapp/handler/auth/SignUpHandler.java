package com.restaurantbackendapp.handler.auth;


import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.di.annotation.CognitoClientId;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.di.annotation.UserPoolId;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.model.validator.SignUpValidator;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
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
            String firstName = body.firstName != null ? body.firstName.trim() : null;
            String lastName = body.lastName != null ? body.lastName.trim() : null;
            body.firstName = firstName;
            body.lastName = lastName;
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

            UserRole userRole;
            if (staffResponse.count() > 0) {
                Map<String, AttributeValue> item = staffResponse.items().get(0);

                String roleString = DynamoDbAttributeHelper.getStringOrEmpty(item, "role");
                userRole = UserRole.WAITER; // Default value

                try {
                    userRole = UserRole.valueOf(roleString); // Will throw if string is blank
                } catch (IllegalArgumentException e) {
                    var errorMsg = String.format("%s: failed to parse UserRole from string literal: \"%s\"", this.getClass().getName(), roleString);
                    context.getLogger().log(errorMsg);
                }
            } else {
                userRole = UserRole.CUSTOMER;
            }

            AdminAddUserToGroupRequest groupRequest = AdminAddUserToGroupRequest.builder()
                    .userPoolId(USER_POOL_ID)
                    .username(body.email)
                    .groupName(userRole.name())
                    .build();
            cognito.adminAddUserToGroup(groupRequest);

//          Save in DB with current user-data
            dynamoDB.putItem(
                    PutItemRequest.builder()
                            .tableName(TABLE_PREFIX + "-Users")
                            .item(DynamoDbMapper.userItem(
                                    body.email,
                                    body.email,
                                    body.firstName,
                                    body.lastName,
                                    userRole.toString()
                            ))
                            .build()
            );

            return createSimpleResponse(201, Map.of("message", "User registered successfully"), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalArgumentException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (UnrecognizedPropertyException e) {
            String unknownField = e.getPropertyName();
            String userMessage = String.format(
                    "Unknown field \"%s\" in the query. Allowed fields: %s.",
                    unknownField,
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("ERROR: " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (UsernameExistsException e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            System.out.println(e.getMessage());
            return createSimpleResponse(409, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (JsonProcessingException e) {
            return createSimpleResponse(400, Map.of("message", "Invalid JSON format in request body."), objectMapper, HttpHeaders.DEFAULT_CORS);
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
