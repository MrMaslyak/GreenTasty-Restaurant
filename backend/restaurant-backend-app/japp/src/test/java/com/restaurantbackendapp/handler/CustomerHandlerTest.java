package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.users.CustomerHandler;
import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.service.UserService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerHandlerTest {

    private CustomerHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private UserService userService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";
    private final String validEmail = "test@example.com";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new CustomerHandler(objectMapper, userService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /customers/options")
    void path_ShouldReturnPath() {
        assertEquals("/customers/options", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK for WAITER with a search query")
    void handle_ShouldReturn200_ForWaiterWithSearchQuery() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of("search", "John"));

        List<CustomerSearchResponse> mockResponse = List.of(); // Empty list is fine for serialization
        when(userService.searchCustomers("John")).thenReturn(mockResponse);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            verify(userService, times(1)).searchCustomers("John");
        }
    }

    @Test
    @DisplayName("Should return 200 OK for ADMIN without a search query (null)")
    void handle_ShouldReturn200_ForAdminWithoutSearchQuery() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(null); // No query parameters passed

        when(userService.searchCustomers(null)).thenReturn(List.of());

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            verify(userService, times(1)).searchCustomers(null);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when userId is missing")
    void handle_ShouldReturn401_WhenUserIdIsEmpty() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(""); // Empty user ID
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized"));
            verifyNoInteractions(userService);
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden when user is neither WAITER nor ADMIN")
    void handle_ShouldReturn403_WhenUserIsNotStaff() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER"); // Invalid role

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Only staff can access this endpoint"));
            verifyNoInteractions(userService);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when token is invalid")
    void handle_ShouldReturn401_WhenTokenIsInvalid() {
        request.setHeaders(Map.of("Authorization", "Bearer bad.token"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Expired token"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Expired token"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on IllegalArgumentException")
    void handle_ShouldReturn400_OnIllegalArgumentException() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            // Mock service to throw IllegalArgumentException
            when(userService.searchCustomers(any())).thenThrow(new IllegalArgumentException("Invalid search criteria"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid search criteria"));
        }
    }

    @Test
    @DisplayName("Should return 500 Internal Server Error on unexpected exceptions")
    void handle_ShouldReturn500_OnUnexpectedException() {
        request.setHeaders(Map.of("Authorization", validToken));
        when(context.getLogger()).thenReturn(logger);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            // Mock service to throw a generic RuntimeException
            when(userService.searchCustomers(any())).thenThrow(new RuntimeException("Database down"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(500, response.getStatusCode());
            assertTrue(response.getBody().contains("Internal Server Error"));

            // Verify the LambdaLogger was called to log the exact error
            verify(logger, times(1)).log(argThat((String msg) -> msg.contains("Error searching customers: Database down")));
        }
    }
}
