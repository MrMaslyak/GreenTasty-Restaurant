package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType;
import software.amazon.awssdk.services.cognitoidentityprovider.model.InitiateAuthRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

import javax.inject.Inject;
import java.util.HashMap;
import java.util.Map;

import static com.restaurantbackendapp.Helper.ResponseHelper.createSimpleResponse;

public class RefreshTokenHandler implements RouteHandler {

    private static final CognitoIdentityProviderClient COGNITO_CLIENT = CognitoIdentityProviderClient.create();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String CLIENT_ID = System.getenv("COGNITO_CLIENT_ID");
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public RefreshTokenHandler() {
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
            Map<String, String> body = OBJECT_MAPPER.readValue(request.getBody(), new TypeReference<>() {
            });
            String refreshToken = body.get("refreshToken");

            if (refreshToken == null || refreshToken.trim().isEmpty()) {
                return createSimpleResponse(400, Map.of("message", "Refresh token is required"), OBJECT_MAPPER, HEADERS);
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

            return createSimpleResponse(200, responseBody, OBJECT_MAPPER, HEADERS);

        }catch (IllegalArgumentException e){
            return createSimpleResponse(400, Map.of("message", e.getMessage()), OBJECT_MAPPER, HEADERS);
        } catch (NotAuthorizedException e) {
            // if the token has expired or is invalid
            context.getLogger().log("Unauthorized refresh attempt: " + e.getMessage());
            return createSimpleResponse(401, Map.of("message", "Refresh token is expired or invalid"), OBJECT_MAPPER, HEADERS);
        }catch (Exception e) {
            context.getLogger().log("Error refreshing token: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), OBJECT_MAPPER, HEADERS);
        }
    }

}