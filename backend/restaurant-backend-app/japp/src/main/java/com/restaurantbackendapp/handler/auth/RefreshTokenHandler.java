package com.restaurantbackendapp.handler.auth;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.di.annotation.CognitoClientId;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

import javax.inject.Inject;
import java.util.HashMap;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class RefreshTokenHandler implements RouteHandler {

    private final CognitoIdentityProviderClient cognitoClient;
    private final ObjectMapper objectMapper;
    private final String clientId;
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public RefreshTokenHandler(
            @CognitoClientId String cognitoClientId,
            ObjectMapper objectMapper,
            CognitoIdentityProviderClient cognitoClient
    ) {
        this.clientId = cognitoClientId;
        this.objectMapper = objectMapper;
        this.cognitoClient = cognitoClient;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/auth/refresh";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            Map<String, String> body = objectMapper.readValue(request.getBody(), new TypeReference<>() {
            });
            String refreshToken = body.get("refreshToken");

            if (refreshToken == null || refreshToken.trim().isEmpty()) {
                return createSimpleResponse(400, Map.of("message", "Refresh token is required"), objectMapper, HEADERS);
            }

            var authResponse = cognitoClient.initiateAuth(InitiateAuthRequest.builder()
                    .authFlow(AuthFlowType.REFRESH_TOKEN_AUTH)
                    .clientId(clientId)
                    .authParameters(Map.of(
                            "REFRESH_TOKEN", refreshToken
                    ))
                    .build());

            var authResult = authResponse.authenticationResult();

            Map<String, String> responseBody = new HashMap<>();
            responseBody.put("accessToken", authResult.accessToken());
            responseBody.put("idToken", authResult.idToken());

            return createSimpleResponse(200, responseBody, objectMapper, HEADERS);

        } catch (IllegalArgumentException e) {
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
        } catch (NotAuthorizedException e) {
            // if the token has expired or is invalid
            context.getLogger().log("Unauthorized refresh attempt: " + e.getMessage());
            return createSimpleResponse(401, Map.of("message", "Refresh token is expired or invalid"), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("Error refreshing token: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

}