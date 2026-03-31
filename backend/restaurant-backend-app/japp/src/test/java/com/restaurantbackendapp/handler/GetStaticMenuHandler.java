package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.menu.GetStaticMenuHandler;
import com.restaurantbackendapp.service.MenuService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetStaticMenuHandlerTest {

    private GetStaticMenuHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private MenuService menuService;

    @Mock
    private Context context;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new GetStaticMenuHandler(objectMapper, menuService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return POST")
    void method_ShouldReturnPost() {
        assertEquals("POST", handler.method());
    }

    @Test
    @DisplayName("path() should return /main/menu/static")
    void path_ShouldReturnPath() {
        assertEquals("/main/menu/static", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK with the static menu URL for ADMIN users")
    void handle_ShouldReturn200_WhenUserIsAdmin() {
        request.setHeaders(Map.of("Authorization", validToken));
        String expectedUrl = "https://s3.bucket.com/static-menu.pdf";

        when(menuService.getStaticMenu()).thenReturn(expectedUrl);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains(expectedUrl));
            verify(menuService, times(1)).getStaticMenu();
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden when user is not an ADMIN")
    void handle_ShouldReturn403_WhenUserIsNotAdmin() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Forbidden: Only ADMIN can access this endpoint."));

            // Verify the service was never called
            verifyNoInteractions(menuService);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when token is invalid or missing")
    void handle_ShouldReturn401_WhenTokenIsInvalid() {
        request.setHeaders(Map.of("Authorization", "Bearer invalid-token"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Token has expired"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized: Token has expired"));

            verifyNoInteractions(menuService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when IllegalArgumentException is thrown")
    void handle_ShouldReturn400_OnIllegalArgumentException() {
        request.setHeaders(Map.of("Authorization", validToken));

        when(menuService.getStaticMenu()).thenThrow(new IllegalArgumentException("Invalid configuration"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid configuration"));
        }
    }
}
