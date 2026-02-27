package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUserGlobalSignOutRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

import java.util.HashMap;
import java.util.Map;
public class SignOutHandler {

    private static final CognitoIdentityProviderClient COGNITO =
            CognitoIdentityProviderClient.create();
    private static final String USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");

    public Map<String, Object> handle(Map<String, Object> request, Context context) {
        try {
            // Take ID Token from header Authorization
            Map<String, String> headers = (Map<String, String>) request.get("headers");

            String authHeader = headers == null ? null :
                    headers.entrySet().stream()
                            .filter(e -> "authorization".equalsIgnoreCase(e.getKey()))
                            .map(Map.Entry::getValue)
                            .findFirst()
                            .orElse(null);

            if (authHeader == null || authHeader.isBlank()) {
                return response(401, "Authorization header is required");
            }

            String idToken = authHeader.startsWith("Bearer ")
                    ? authHeader.substring(7)
                    : authHeader;

            // Decode JWT payload
            String username = extractUsernameFromJwt(idToken);

            // adminUserGlobalSignOut
            COGNITO.adminUserGlobalSignOut(
                    AdminUserGlobalSignOutRequest.builder()
                            .userPoolId(USER_POOL_ID)
                            .username(username)
                            .build()
            );

            return response(200, "Successfully logged out");

        } catch (NotAuthorizedException e) {
            return response(401, "Invalid or expired token");
        } catch (Exception e) {
            context.getLogger().log("Sign-out error: " + e.getMessage());
            return response(500, "Internal server error");
        }
    }

    private String extractUsernameFromJwt(String token) {
        // JWT = header.payload.signature — decode payload
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new IllegalArgumentException("Invalid JWT");

        String payload = new String(
                java.util.Base64.getUrlDecoder().decode(parts[1])
        );

        // Take "sub"
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper =
                    new com.fasterxml.jackson.databind.ObjectMapper();
            Map<String, Object> claims = mapper.readValue(payload, Map.class);

            Object username = claims.get("cognito:username");
            if (username == null) username = claims.get("sub");
            if (username == null) throw new IllegalArgumentException("No username in token");

            return username.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse JWT payload", e);
        }
    }

    private Map<String, Object> response(int statusCode, String message) {
        Map<String, Object> result = new HashMap<>();
        result.put("statusCode", statusCode);
        result.put("body", "{\"message\": \"" + message + "\"}");
        result.put("headers", Map.of(
                "Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*"
        ));
        return result;
    }
}