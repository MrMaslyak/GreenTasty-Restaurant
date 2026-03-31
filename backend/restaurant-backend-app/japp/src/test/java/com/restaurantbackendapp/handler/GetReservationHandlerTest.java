package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.GetReservationHandler;
import com.restaurantbackendapp.model.enums.ClientType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetReservationHandler Unit Tests")
class GetReservationHandlerTest {

    private static final String TEST_EMAIL = "user@example.com";
    private static final String TEST_TOKEN = "Bearer valid.jwt.token";

    @Mock
    private Context context;

    @Mock
    private ReservationService reservationService;

    private ObjectMapper objectMapper;
    private GetReservationHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new GetReservationHandler(reservationService, objectMapper);
    }

    // ─── HAPPY PATH ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 200 with reservation details for authenticated user")
    void shouldReturn200WithReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            var nullQuery = new ReservationsQuery(null, null, null);
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);
            jwtUtil.when(() -> JWTUtil.extractRole(eq(TEST_TOKEN), any())).thenReturn(UserRole.CUSTOMER.toString());
            when(reservationService.getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery)).thenReturn(List.of(reservation()));

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));

            JsonNode body = objectMapper.readTree(response.getBody());
            assertEquals(1, body.get("reservations").size());
            assertEquals("res-001", body.get("reservations").get(0).get("reservationId").asText());

            verify(reservationService).getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery);
        }
    }

    @Test
    @DisplayName("Should return 200 with empty list when user has no reservations")
    void shouldReturn200WithEmptyListWhenNoReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            var nullQuery = new ReservationsQuery(null, null, null);
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);
            jwtUtil.when(() -> JWTUtil.extractRole(eq(TEST_TOKEN), any())).thenReturn(UserRole.CUSTOMER.toString());
            when(reservationService.getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery)).thenReturn(List.of());

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            JsonNode body = objectMapper.readTree(response.getBody());
            assertEquals(0, body.get("reservations").size());

            verify(reservationService).getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery);
        }
    }

    // ─── TOKEN ERROR CASES ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 401 when Authorization header is missing")
    void shouldReturn401WhenTokenMissing() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any()))
                    .thenThrow(new InvalidTokenException("Authorization header is required"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Expired or invalid token"));
        }
    }

    @Test
    @DisplayName("Should return 401 when token is invalid or malformed")
    void shouldReturn401WhenTokenInvalid() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn("bad.token");
            jwtUtil.when(() -> JWTUtil.extractEmail(eq("bad.token"), any()))
                    .thenThrow(new InvalidTokenException("Invalid token"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken("bad.token"), context, new HashMap<>());

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Expired or invalid token"));
        }
    }

    @Test
    @DisplayName("Should return 400 when NullPointerException is thrown during token extraction")
    void shouldReturn400WhenNullPointerException() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenThrow(new NullPointerException());

            APIGatewayProxyResponseEvent response =
                    handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing token"));
        }
    }

    // ─── SERVICE ERROR CASES ────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 400 when reservation service raises ItemNotFoundException")
    void shouldReturn400WhenServiceThrowsItemNotFound() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            var nullQuery = new ReservationsQuery(null, null, null);
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);
            jwtUtil.when(() -> JWTUtil.extractRole(eq(TEST_TOKEN), any())).thenReturn(UserRole.CUSTOMER.toString());
            when(reservationService.getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery))
                    .thenThrow(new ItemNotFoundException("Table not found"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(400, response.getStatusCode());
            JsonNode body = objectMapper.readTree(response.getBody());
            assertEquals("Table not found", body.get("message").asText());
        }
    }

    // ─── RESPONSE VALIDATION ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Should include default CORS headers in successful response")
    void shouldIncludeCorsHeaders() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            var nullQuery = new ReservationsQuery(null, null, null);
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);
            jwtUtil.when(() -> JWTUtil.extractRole(eq(TEST_TOKEN), any())).thenReturn(UserRole.CUSTOMER.toString());
            when(reservationService.getReservations(TEST_EMAIL, UserRole.CUSTOMER, nullQuery)).thenReturn(List.of());

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
            assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        }
    }

    @Test
    @DisplayName("Handler should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/reservations", handler.path());
    }

    private static APIGatewayProxyRequestEvent buildRequestWithToken(String token) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", token));
        return request;
    }

    @Test
    @DisplayName("Should return 400 and log error when role in token is invalid")
    void shouldReturn400WhenRoleIsInvalid() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            // Mock Logger
            LambdaLogger mockLogger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(mockLogger);

            // Mock Token extraction
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            // Return a string that does NOT exist in UserRole enum
            String invalidRole = "INVALID_ROLE_NAME";
            jwtUtil.when(() -> JWTUtil.extractRole(eq(TEST_TOKEN), any())).thenReturn(invalidRole);

            // Act
            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            // Assert
            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("No enum constant"));

            // Verify that the error was logged to the Lambda context
            verify(mockLogger).log(argThat((String msg) ->
                    msg.contains("IllegalArgumentException") && msg.contains(invalidRole)
            ));

            // Verify service was never called
            verifyNoInteractions(reservationService);
        }
    }

    private static ReservationDetailResponse reservation() {
        return new ReservationDetailResponse(
                "res-001",
                ReservationStatus.RESERVED,
                "123 Main St",
                "loc-1",
                1,
                "2026-06-01",
                "10:00:00 - 11:30:00",
                2,
                4,
                1,
                "waiter-1",
                ClientType.CUSTOMER,
                "John Doe"
        );
    }

}
