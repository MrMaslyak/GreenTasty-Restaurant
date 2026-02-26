package com.restaurantbackendapp.handler;


import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.model.validator.SignUpValidator;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;


import java.util.HashMap;
import java.util.Map;

public class SignUpHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
    private final String TABLE_PREFIX = System.getenv("TABLE_PREFIX") != null
            ? System.getenv("TABLE_PREFIX") : "dev";
    private final SignUpValidator validator = new SignUpValidator();

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.create();
        DynamoDbClient dynamoDB = DynamoDbClient.create();

        try {
            // Parse body
            String bodyStr = (String) request.get("body");
            SignUpRequest body = objectMapper.readValue(bodyStr, SignUpRequest.class);
            context.getLogger().log("Parsed email: " + body.email);

            // Validate input
            validator.validate(body);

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
                                            .name("firstName")
                                            .value(body.firstName)
                                            .build(),
                                    AttributeType.builder()
                                            .name("lastName")
                                            .value(body.lastName)
                                            .build()

                            )
                            .build()
            );
            context.getLogger().log("Cognito signUp success");

//          Save in DB with current user-data
            dynamoDB.putItem(
                    PutItemRequest.builder()
                            .tableName(TABLE_PREFIX + "-Users")
                            .item(DynamoDbMapper.userItem(
                                    body.email,
                                    body.email,
                                    body.firstName,
                                    body.lastName,
                                    "ROLE"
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
}