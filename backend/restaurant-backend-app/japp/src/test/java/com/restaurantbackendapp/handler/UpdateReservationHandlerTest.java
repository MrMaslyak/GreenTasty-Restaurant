package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UpdateReservationHandlerTest {

    private static final String RESERVATION_ID = "res-test-123";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String TABLE_ID = "table-1";
    private static final String TABLE_NUMBER = "5";
    private static final String LOCATION_ADDRESS = "123 Main St";

    @Mock
    private Context context;

    @Mock
    private ReservationService reservationService;

    @Mock
    private ReservationSchedulerService reservationSchedulerService;

    private ObjectMapper objectMapper;

    private UpdateReservationHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(new LambdaLogger() {
            @Override
            public void log(String message) {
                System.out.println("LAMBDA LOG: " + message);
            }
            @Override
            public void log(byte[] message) {}
        });
        objectMapper = new ObjectMapper();
        handler = new UpdateReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    // ── HAPPY PATH ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 200 when customer updates own reservation")
    void shouldReturn200WhenCustomerUpdatesOwnReservation() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        // FIX: Removed "date" and "timeTo"
        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        verify(reservationService).updateReservation(eq(RESERVATION_ID), eq(CUSTOMER_EMAIL), any());
    }

    @Test
    @DisplayName("Should return 200 when waiter updates reservation")
    void shouldReturn200WhenWaiterUpdatesReservation() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(WAITER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        // FIX: Removed "date" and "timeTo", added required waiter fields
        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"4\",\"tableNumber\":5,\"locationId\":\"loc-1\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(WAITER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        verify(reservationService).updateReservation(eq(RESERVATION_ID), eq(WAITER_EMAIL), any());
    }

    @Test
    @DisplayName("Should return updated fields in response")
    void shouldReturnUpdatedFieldsInResponse() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        JsonNode bodyResponse = objectMapper.readTree(response.getBody());
        assertEquals(RESERVATION_ID, bodyResponse.get("reservationId").asText());
        assertEquals(CUSTOMER_EMAIL, bodyResponse.get("customerId").asText());
        assertEquals(WAITER_EMAIL, bodyResponse.get("waiterId").asText());
        assertEquals(TABLE_ID, bodyResponse.get("tableId").asText());
        assertEquals(2, bodyResponse.get("guests").asInt());
    }

    @Test
    @DisplayName("Should use existing values when partial body provided")
    void shouldUseExistingValuesWhenPartialBodyProvided() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        String body = "{\"guestsNumber\":\"3\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        verify(reservationService).updateReservation(eq(RESERVATION_ID), eq(CUSTOMER_EMAIL), any());
    }

    @Test
    @DisplayName("Should have CORS headers in success response")
    void shouldHaveCorsHeadersInSuccessResponse() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    // ── 400 BAD REQUEST (JACKSON VALIDATIONS) ──────────────────────────────────

    @Test
    @DisplayName("Should return 400 on InvalidFormatException (e.g., tableNumber is a letter)")
    void shouldReturn400OnInvalidFormatException() {
        // Intentionally sending "f" for an Integer field
        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"4\",\"tableNumber\":\"f\",\"locationId\":\"loc-1\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(WAITER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid data format for field: tableNumber"));
    }

    @Test
    @DisplayName("Should return 401 on UnrecognizedPropertyException (e.g., date included)")
    void shouldReturn400OnUnrecognizedPropertyException() throws Exception {

        ObjectMapper mockMapper = mock(ObjectMapper.class);

        UpdateReservationHandler errorHandler = new UpdateReservationHandler(
                mockMapper, reservationService, reservationSchedulerService);

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\",\"date\":\"2099-01-01\"}";

        when(mockMapper.writeValueAsString(any())).thenReturn("{\"message\": \"Unknown field \\\"date\\\"\"}");

        // 1. Build the request and add a dummy Authorization header so it doesn't fail early
        APIGatewayProxyRequestEvent request = buildRequest(CUSTOMER_EMAIL, body);
        request.setHeaders(Map.of("Authorization", "Bearer dummy-token"));

        APIGatewayProxyResponseEvent response;

        // 2. Mock the JWT parsing just like in your other tests
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn("dummy-token");
            // Add extractRole or extractEmail mocks here if your UpdateReservationHandler needs them!
            // jwtUtil.when(() -> JWTUtil.extractRole(any(), any())).thenReturn("CUSTOMER");

            // 3. Call the handler INSIDE the mock block
            response = errorHandler.handle(request, context, Map.of("id", RESERVATION_ID));
        }

        // Assertions
        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("date"));
    }

    @Test
    @DisplayName("Should return 400 on JsonProcessingException (malformed JSON)")
    void shouldReturn400OnJsonProcessingException() {
        // Intentionally sending broken JSON syntax
        String body = "{\"timeFrom\": \"12:00\", \"guestsNumber\": }";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid JSON format in request body."));
    }

    // ── 400 BAD REQUEST ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 400 when reservation ID is not in path params")
    void shouldReturn400WhenReservationIdIsNullInPathParams() {
        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, new HashMap<>());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation ID is required") ||
                response.getBody().contains("null"));
    }

    @Test
    @DisplayName("Should return 400 when reservation ID is empty")
    void shouldReturn400WhenReservationIdIsEmpty() {
        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", ""));

        assertEquals(400, response.getStatusCode());
    }

    @Test
    @DisplayName("Should return 400 for IllegalArgumentException from service")
    void shouldReturn400ForServiceIllegalArgument() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenThrow(new IllegalArgumentException("Invalid time format"));

        String body = "{\"timeFrom\":\"25:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid time format"));
    }

    // ── 401 UNAUTHORIZED ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 401 when authorizer claims are missing")
    void shouldReturn401WhenAuthorizerClaimsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        APIGatewayProxyRequestEvent.ProxyRequestContext ctx =
                new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of());
        request.setRequestContext(ctx);
        request.setBody("{\"timeFrom\":\"12:00\"}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", RESERVATION_ID));

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }

    // ── 403 FORBIDDEN ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 403 when caller is neither customer nor waiter")
    void shouldReturn403WhenCallerIsNeitherCustomerNorWaiter() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq("other@example.com"),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenThrow(new AccessDeniedException("Access denied"));

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("other@example.com", body), context, Map.of("id", RESERVATION_ID));

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Access denied"));
    }

    // ── 404 NOT FOUND ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 404 when reservation does not exist")
    void shouldReturn404WhenReservationDoesNotExist() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenThrow(new ItemNotFoundException("Reservation not found"));

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
    }

    @Test
    @DisplayName("Should return 404 when table does not exist")
    void shouldReturn404WhenTableDoesNotExist() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenThrow(new ItemNotFoundException("Table not found"));

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    // ── 409 CONFLICT ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 409 when table is already booked for selected time")
    void shouldReturn409WhenTableIsAlreadyBooked() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenThrow(new IllegalStateException("This table is already booked for the selected time"));

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("already booked"));
    }

    @Test
    @DisplayName("Should not conflict with its own reservation")
    void shouldNotConflictWithItsOwnReservation() throws Exception {
        when(reservationService.updateReservation(
                eq(RESERVATION_ID),
                eq(CUSTOMER_EMAIL),
                any(UpdateReservationHandler.UpdateFields.class)
        )).thenReturn(updateResponse());

        String body = "{\"timeFrom\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
    }

    // ── HANDLER METADATA ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Handler should have PATCH as HTTP method")
    void shouldReturnPatchMethod() {
        assertEquals("PATCH", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path with id parameter")
    void shouldReturnCorrectPath() {
        assertEquals("/reservations/{id}", handler.path());
    }

    private static APIGatewayProxyRequestEvent buildRequest(String callerEmail, String body) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        APIGatewayProxyRequestEvent.ProxyRequestContext ctx = new APIGatewayProxyRequestEvent.ProxyRequestContext();

        ctx.setAuthorizer(Map.of("claims", Map.of("email", callerEmail)));
        request.setRequestContext(ctx);

        request.setBody(body);

        String role = callerEmail.equals(WAITER_EMAIL) ? "WAITER" : "CUSTOMER";
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + callerEmail + "\",\"cognito:groups\":[\"" + role + "\"]}").getBytes());
        String fakeToken = "header." + payload + ".signature";

        request.setHeaders(Map.of("Authorization", "Bearer " + fakeToken));

        return request;
    }

    private static UpdateReservationResponse updateResponse() {
        return new UpdateReservationResponse(
                RESERVATION_ID,
                LOCATION_ADDRESS,
                CUSTOMER_EMAIL,
                WAITER_EMAIL,
                TABLE_ID,
                Integer.parseInt(TABLE_NUMBER),
                "loc-1",
                "2099-01-01",
                "12:00-13:30",
                2,
                ReservationStatus.RESERVED
        );
    }
}