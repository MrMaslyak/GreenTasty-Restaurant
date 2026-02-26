package com.restaurantbackendapp.handler;


import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.model.validator.SignUpValidator;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;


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
        // Создаём клиентов внутри метода
        CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.create();
        DynamoDbClient dynamoDB = DynamoDbClient.create();

        try {
            // Парсим body
            String bodyStr = (String) request.get("body");
            SignUpRequest body = objectMapper.readValue(bodyStr, SignUpRequest.class);
            context.getLogger().log("Parsed email: " + body.email);

            // Validate input
            validator.validate(body);

            // Регистрируем в Cognito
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
                                            .build()
                            )
                            .build()
            );
            context.getLogger().log("Cognito signUp success");


            // Сохраняем firstName, lastName в DynamoDB Users
            String now = java.time.Instant.now().toString();
            Map<String, software.amazon.awssdk.services.dynamodb.model.AttributeValue> item = new HashMap<>();
            item.put("userId",    software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(body.email).build());
            item.put("email",     software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(body.email).build());
            item.put("firstName", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(body.firstName).build());
            item.put("lastName",  software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(body.lastName).build());
            item.put("role",      software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("ROLE").build());
            item.put("createdAt", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(now).build());
            item.put("updatedAt", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s(now).build());

            dynamoDB.putItem(software.amazon.awssdk.services.dynamodb.model.PutItemRequest.builder()
                    .tableName(TABLE_PREFIX + "-Users")
                    .item(item)
                    .build());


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