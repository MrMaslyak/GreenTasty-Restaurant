package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.RefreshTokenHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RefreshTokenHandlerTest {

    static {
        System.setProperty("aws.region", "eu-north-1");
        System.setProperty("aws.accessKeyId", "test");
        System.setProperty("aws.secretAccessKey", "test");
    }

    @Mock
    private CognitoIdentityProviderClient cognito;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private RefreshTokenHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);

        String testClientId = "cognito-client-id-1";
        ObjectMapper objectMapper = new ObjectMapper();

        handler = new RefreshTokenHandler(testClientId, objectMapper, cognito);
    }

    private APIGatewayProxyRequestEvent buildRequest(String refreshToken) {
        String body = refreshToken != null
                ? String.format("{\"refreshToken\":\"%s\"}", refreshToken)
                : "{\"refreshToken\":null}";
        return new APIGatewayProxyRequestEvent().withBody(body);
    }

    private void mockSuccessfulAuth() {
        AuthenticationResultType authResult = AuthenticationResultType.builder()
                .idToken("test-id-token")
                .accessToken("test-access-token")
                .build();

        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenReturn(InitiateAuthResponse.builder()
                        .authenticationResult(authResult)
                        .build());
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn200WhenValidRefreshToken() {
        mockSuccessfulAuth();

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("valid-refresh-token"), context, null);

        assertEquals(200, response.getStatusCode());
    }

    // ===== VALIDATION 400 =====

    @Test
    void shouldReturn400WhenRefreshTokenIsEmpty() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(""), context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenRefreshTokenIsNull() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(null), context, null);

        assertEquals(400, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenBodyIsNull() {
        var request = new APIGatewayProxyRequestEvent().withBody(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
    }

    // ===== UNAUTHORIZED 401 =====

    @Test
    void shouldReturn401WhenRefreshTokenIsExpired() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(NotAuthorizedException.builder()
                        .message("Refresh Token has expired").build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("expired-refresh-token"), context, null);

        assertEquals(401, response.getStatusCode());
    }

    @Test
    void shouldReturn401WhenRefreshTokenIsInvalid() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(NotAuthorizedException.builder()
                        .message("Invalid Refresh Token").build());

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("invalid-token"), context, null);

        assertEquals(401, response.getStatusCode());
    }

    // ===== SERVER ERROR 500 =====

    @Test
    void shouldReturn500WhenCognitoFails() {
        when(cognito.initiateAuth(any(InitiateAuthRequest.class)))
                .thenThrow(new RuntimeException("Cognito connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("valid-refresh-token"), context, null);

        assertEquals(500, response.getStatusCode());
    }
}