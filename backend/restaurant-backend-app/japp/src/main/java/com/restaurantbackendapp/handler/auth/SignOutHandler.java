package com.restaurantbackendapp.handler.auth;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.UserPoolId;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUserGlobalSignOutRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;
import software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest;

import javax.inject.Inject;
import java.util.Base64;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class SignOutHandler implements RouteHandler {

    private final CognitoIdentityProviderClient cognitoClient;
    private final String userPoolId;
    private final ObjectMapper objectMapper;
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public SignOutHandler(
            @UserPoolId String userPoolId,
            ObjectMapper objectMapper,
            CognitoIdentityProviderClient cognitoClient
    ) {
        this.userPoolId = userPoolId;
        this.objectMapper = objectMapper;
        this.cognitoClient = cognitoClient;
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
            Map<String, String> headers = request.getHeaders();
            String authHeader = headers == null ? null :
                    headers.entrySet().stream()
                            .filter(e -> "authorization".equalsIgnoreCase(e.getKey()))
                            .map(Map.Entry::getValue)
                            .findFirst()
                            .orElse(null);

            if (authHeader == null || authHeader.isBlank()) {
                return createSimpleResponse(401, Map.of("message", "Authorization header is required"), objectMapper, HEADERS);
            }

            String idToken = authHeader.startsWith("Bearer ") ? authHeader.substring(7) : authHeader;
            String username = extractUsernameFromJwt(idToken);

            String refreshToken = null;
            if (request.getBody() != null && !request.getBody().isBlank()) {
                Map<String, String> body = objectMapper.readValue(request.getBody(), Map.class);
                refreshToken = body.get("refreshToken");
            }
            String appClientId = System.getenv("COGNITO_CLIENT_ID");

            if (refreshToken != null && !refreshToken.isBlank()) {
                cognitoClient.revokeToken(
                        RevokeTokenRequest.builder()
                                .token(refreshToken)
                                .clientId(appClientId)
                                .build()
                );
            }

            cognitoClient.adminUserGlobalSignOut(
                    AdminUserGlobalSignOutRequest.builder()
                            .userPoolId(userPoolId)
                            .username(username)
                            .build()
            );

            return createSimpleResponse(200, Map.of("message", "Successfully logged out"), objectMapper, HEADERS);

        } catch (NotAuthorizedException e) {
            return createSimpleResponse(401, Map.of("message", "Invalid or expired token"), objectMapper, HEADERS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("Sign-out error: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private String extractUsernameFromJwt(String token) {
        // JWT = header.payload.signature — decode payload
        String[] parts = token.split("\\.");
        if (parts.length < 2) throw new InvalidTokenException("Invalid JWT format");

        // Take "sub"
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
            Map<String, Object> claims = objectMapper.readValue(payload, Map.class);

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