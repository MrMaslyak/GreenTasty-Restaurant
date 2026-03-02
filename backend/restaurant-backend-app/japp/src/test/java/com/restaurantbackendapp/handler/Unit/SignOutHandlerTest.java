package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.restaurantbackendapp.handler.SignOutHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUserGlobalSignOutRequest;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminUserGlobalSignOutResponse;
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException;

import java.lang.reflect.Field;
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
        handler = new SignOutHandler();
        injectStaticField("COGNITO", cognitoClient);
    }

    private void injectStaticField(String fieldName, Object value) throws Exception {
        Field field = SignOutHandler.class.getDeclaredField(fieldName);
        field.setAccessible(true);

        Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        unsafe.putObject(unsafe.staticFieldBase(field), unsafe.staticFieldOffset(field), value);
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
    void handle_accessToken_returns200() {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"RS256\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"username\":\"testuser\",\"sub\":\"testuser\"}".getBytes());
        String jwt = header + "." + payload + ".signature";

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenReturn(AdminUserGlobalSignOutResponse.builder().build());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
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
    void handle_unexpectedException_returns500() {
        String jwt = buildJwt("testuser");

        when(cognitoClient.adminUserGlobalSignOut(any(AdminUserGlobalSignOutRequest.class)))
                .thenThrow(new RuntimeException("Unexpected error"));
        when(context.getLogger()).thenReturn(logger);

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + jwt));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
        verify(logger).log(contains("Sign-out error:"));
    }
}

