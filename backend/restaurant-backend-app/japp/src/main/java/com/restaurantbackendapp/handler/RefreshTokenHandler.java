package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.HashMap;
import java.util.Map;

public class RefreshTokenHandler {

    private static final CognitoIdentityProviderClient COGNITO_CLIENT = CognitoIdentityProviderClient.create();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");

    public RefreshTokenHandler() {}

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        try {
            String bodyString = (String) request.get("body");

            Map<String, String> body = OBJECT_MAPPER.readValue(bodyString, new TypeReference<>() {});
            String refreshToken = body.get("refreshToken");

            if (refreshToken == null || refreshToken.trim().isEmpty()) {
                return createResponse(400, Map.of("message", "Refresh token is required"));
            }

            var authResponse = COGNITO_CLIENT.initiateAuth(InitiateAuthRequest.builder()
                    .authFlow(AuthFlowType.REFRESH_TOKEN_AUTH)
                    .clientId(CLIENT_ID)
                    .authParameters(Map.of(
                            "REFRESH_TOKEN", refreshToken
                    ))
                    .build());

            var authResult = authResponse.authenticationResult();

            Map<String, String> responseBody = new HashMap<>();
            responseBody.put("accessToken", authResult.accessToken());
            responseBody.put("idToken", authResult.idToken());

            return createResponse(200, responseBody);

        } catch (NotAuthorizedException e) {
            // if the token has expired or is invalid
            context.getLogger().log("Unauthorized refresh attempt: " + e.getMessage());
            return createResponse(400, Map.of("message", "Invalid or expired refresh token"));

        } catch (Exception e) {
            context.getLogger().log("Error refreshing token: " + e.getMessage());
            return createResponse(500, Map.of("message", "Internal server error"));
        }
    }

    private Map<String, Object> createResponse(int statusCode, Object body) {
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", statusCode);
        try {
            response.put("body", OBJECT_MAPPER.writeValueAsString(body));
        } catch (Exception e) {
            response.put("body", "{\"message\": \"Internal serialization error\"}");
        }
        response.put("headers", Map.of(
                "Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*"
        ));
        return response;
    }
}