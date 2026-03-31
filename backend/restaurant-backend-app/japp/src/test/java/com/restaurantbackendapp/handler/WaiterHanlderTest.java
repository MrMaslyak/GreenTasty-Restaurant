package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.users.WaiterHandler;
import com.restaurantbackendapp.model.response.WaiterWithRateResponse;
import com.restaurantbackendapp.service.StaffService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WaiterHandlerTest {

    private WaiterHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private StaffService staffService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";
    private final String validEmail = "customer@example.com";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new WaiterHandler(objectMapper, staffService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /details/waiter/{id}")
    void path_ShouldReturnPath() {
        assertEquals("/details/waiter/{id}", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK with waiter details when valid ID is provided")
    void handle_ShouldReturn200_WithValidId() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", "w-123");

        WaiterWithRateResponse mockResponse = new WaiterWithRateResponse(
                "w-123", "John Doe", 4.8, "https://avatar.url"
        );
        when(staffService.getWaiterById("w-123")).thenReturn(mockResponse);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("John Doe"));
            assertTrue(response.getBody().contains("4.8"));
            verify(staffService, times(1)).getWaiterById("w-123");
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when userId is null or empty")
    void handle_ShouldReturn401_WhenUserIdIsEmpty() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", "w-123");

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(""); // Empty user ID

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized"));
            verifyNoInteractions(staffService);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when token is invalid")
    void handle_ShouldReturn401_WhenTokenIsInvalid() {
        request.setHeaders(Map.of("Authorization", "Bearer bad.token"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Invalid JWT signature"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid JWT signature"));
            verifyNoInteractions(staffService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when path parameter 'id' is missing or invalid")
    void handle_ShouldReturn400_WhenIdIsInvalid() {
        request.setHeaders(Map.of("Authorization", validToken));
        // pathParams is null in this scenario

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            // Mock the service throwing an error because 'id' is null
            when(staffService.getWaiterById(null)).thenThrow(new IllegalArgumentException("Waiter ID cannot be null"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Waiter ID cannot be null"));
        }
    }

    @Test
    @DisplayName("Should return 500 Internal Server Error on unexpected exceptions")
    void handle_ShouldReturn500_OnUnexpectedException() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", "w-123");

        when(context.getLogger()).thenReturn(logger);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            // Mock service to throw a generic RuntimeException
            when(staffService.getWaiterById(any())).thenThrow(new RuntimeException("Database connection timeout"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(500, response.getStatusCode());
            assertTrue(response.getBody().contains("Internal Server Error"));

            // Verify the LambdaLogger was called to log the exact error
            // Note: There is a typo in your handler logger ("searching customers"), checking for that exact string
            verify(logger, times(1)).log(argThat((String msg) -> msg.contains("Error searching customers: Database connection timeout")));
        }
    }
}
