package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.auth.SignOutHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.*;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SignOutHandlerTest {

    static {
        System.setProperty("aws.region", "eu-north-1");
        System.setProperty("aws.accessKeyId", "test");
        System.setProperty("aws.secretAccessKey", "test");
    }

    @Mock
    private CognitoIdentityProviderClient cognitoClient;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private SignOutHandler handler;

    // Builds a minimal valid JWT: header.payload.signature
    // payload contains cognito:username
    private String buildJwt(String username) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"cognito:username\":\"" + username + "\",\"sub\":\"" + username + "\"}").getBytes());
        return header + "." + payload + ".signature";
    }

    @BeforeEach
    void setUp() throws Exception {
        String testPoolId = "cognito-pool-id-1";
        ObjectMapper objectMapper = new ObjectMapper();
        handler = new SignOutHandler(testPoolId, objectMapper, cognitoClient);
    }

    @Test
    void handle_validBearerToken_returns200() {
        String username = "testuser";
        String jwt = buildJwt(username);

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("Successfully logged out"));
        verify(cognitoClient).adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class));
    }

    @Test
    void handle_tokenWithoutBearerPrefix_returns200() {
        String username = "testuser";
        String jwt = buildJwt(username);

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("Successfully logged out"));
    }

    @Test
    void handle_caseInsensitiveAuthorizationHeader_returns200() {
        String username = "testuser";
        String jwt = buildJwt(username);

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        // lowercase 'authorization'
        Map<String, String> headers = new HashMap<>();
        headers.put("authorization", "Bearer " + jwt);
        request.setHeaders(headers);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("Successfully logged out"));
    }

    @Test
    void handle_nullHeaders_returns401() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(cognitoClient);
    }

    @Test
    void handle_missingAuthorizationHeader_returns401() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Content-Type", "application/json"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(cognitoClient);
    }

    @Test
    void handle_blankAuthorizationHeader_returns401() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "   ");
        request.setHeaders(headers);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(cognitoClient);
    }

    @Test
    void handle_notAuthorizedException_returns401() {
        String jwt = buildJwt("testuser");

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenThrow(NotAuthorizedException.builder().message("Not authorized").build());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid or expired token"));
    }

    @Test
    void handle_invalidJwtFormat_returns401() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer not.a.valid.jwt.token.here"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
    }

    @Test
    void handle_jwtWithNoUsernameClaim_returns401() {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"testuser\"}".getBytes());
        String jwt = header + "." + payload + ".signature";

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
    }

    @Test
    void method_shouldReturnPost() {
        assertEquals("POST", handler.method());
    }

    @Test
    void path_shouldReturnSignOutPath() {
        assertEquals("/auth/sign-out", handler.path());
    }

    @Test
    void handle_withRefreshToken_callsRevokeToken() {
        // Arrange
        String username = "testuser";
        String jwt = buildJwt(username);
        String refreshToken = "some-refresh-token";

        // Set mock environment variable for the test if possible,
        // or acknowledge it will be null in the builder
        String expectedClientId = System.getenv("COGNITO_CLIENT_ID");

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody("{\"refreshToken\":\"" + refreshToken + "\"}");

        // Stub Admin Sign Out
        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        // Stub Revoke Token
        // Note: software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenResponse
        when(cognitoClient.revokeToken(any(software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest.class)))
                .thenReturn(software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenResponse.builder().build());

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        // Assert
        assertEquals(200, response.getStatusCode());

        // Verify revokeToken was called with correct parameters
        verify(cognitoClient).revokeToken((RevokeTokenRequest) argThat((RevokeTokenRequest revokeReq) ->
                revokeReq.token().equals(refreshToken) &&
                        (revokeReq.clientId() == null || revokeReq.clientId().equals(expectedClientId))
        ));

        // Ensure global sign out still happens
        verify(cognitoClient).adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class));
    }

    @Test
    void handle_emptyBody_skipsRevokeToken() {
        // Arrange
        String jwt = buildJwt("testuser");
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody("   "); // Blank body

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        // Act
        handler.handle(request, context, Map.of());

        // Assert
        verify(cognitoClient, never()).revokeToken(any(software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest.class));
        verify(cognitoClient).adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class));
    }

    @Test
    void handle_bodyWithoutRefreshToken_skipsRevokeToken() {
        // Arrange
        String jwt = buildJwt("testuser");
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));
        request.setBody("{\"otherField\":\"no-token-here\"}");

        lenient().when(cognitoClient.revokeToken(any(RevokeTokenRequest.class)))
                .thenReturn(RevokeTokenResponse.builder().build());

        // Act
        handler.handle(request, context, Map.of());

        // Assert
        verify(cognitoClient, never()).revokeToken(any(software.amazon.awssdk.services.cognitoidentityprovider.model.RevokeTokenRequest.class));
    }
}

