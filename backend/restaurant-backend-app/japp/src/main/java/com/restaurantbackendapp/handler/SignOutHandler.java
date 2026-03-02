package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUserGlobalSignOutRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

import javax.inject.Inject;
import java.util.Base64;
import java.util.Map;

import static com.restaurantbackendapp.Helper.ResponseHelper.createSimpleResponse;

public class SignOutHandler implements RouteHandler {

    private static CognitoIdentityProviderClient COGNITO =
            CognitoIdentityProviderClient.create();
    private static String USER_POOL_ID = System.getenv("COGNITO_USER_POOL_ID");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
        public SignOutHandler() {
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/auth/sign-out";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            // Take ID Token from header Authorization
            Map<String, String> headers = request.getHeaders();

            String authHeader = headers == null ? null :
                    headers.entrySet().stream()
                            .filter(e -> "authorization".equalsIgnoreCase(e.getKey()))
                            .map(Map.Entry::getValue)
                            .findFirst()
                            .orElse(null);

            if (authHeader == null || authHeader.isBlank()) {
                return createSimpleResponse(401, Map.of("message", "Authorization header is required"), OBJECT_MAPPER, HEADERS);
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

            return createSimpleResponse(200, Map.of("message", "Successfully logged out"), OBJECT_MAPPER, HEADERS);

        } catch (NotAuthorizedException e) {
            return createSimpleResponse(401, Map.of("message", "Invalid or expired token"), OBJECT_MAPPER, HEADERS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), OBJECT_MAPPER, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("Sign-out error: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), OBJECT_MAPPER, HEADERS);
        }
    }

    private String extractUsernameFromJwt(String token) {
        // JWT = header.payload.signature — decode payload
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new InvalidTokenException("Invalid JWT format");

        // Take "sub"
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            Map<String, Object> claims = OBJECT_MAPPER.readValue(payload, Map.class);

            Object username = claims.getOrDefault("cognito:username", claims.get("username"));
            if (username == null) throw new InvalidTokenException("No username claim in token");

            return username.toString();
        } catch (InvalidTokenException e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidTokenException("Failed to parse JWT payload", e);
        }
    }
}