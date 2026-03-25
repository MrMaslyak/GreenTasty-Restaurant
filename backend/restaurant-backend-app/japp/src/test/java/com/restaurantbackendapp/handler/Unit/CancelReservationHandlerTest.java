package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.CancelReservationHandler;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CancelReservationHandlerTest {

    private static final String RESERVATION_ID = "res-test-123";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";

    @Mock
    private Context context;

    @Mock
    private ReservationService reservationService;

    @Mock
    private ReservationSchedulerService reservationSchedulerService;

    private ObjectMapper objectMapper;
    private CancelReservationHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new CancelReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    @Test
    void shouldReturn200WhenCustomerCancelsOwnReservation() throws Exception {
        Reservation canceledReservation = canceledReservation();
        when(reservationService.cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL)).thenReturn(canceledReservation);

        var response =
                handler.handle(buildRequest(CUSTOMER_EMAIL), context, pathParams());

        assertEquals(200, response.getStatusCode());

        JsonNode body = objectMapper.readTree(response.getBody());
        assertEquals(RESERVATION_ID, body.get("reservationId").asText());
        assertEquals(CUSTOMER_EMAIL, body.get("customerId").asText());
        assertEquals(WAITER_EMAIL, body.get("waiterId").asText());
        assertEquals("table-1", body.get("tableId").asText());
        assertEquals("loc-1", body.get("locationId").asText());
        assertEquals(2, body.get("guestsCount").asInt());
        assertEquals(canceledReservation.startTime, body.get("startTime").asText());
        assertEquals(canceledReservation.endTime, body.get("endTime").asText());
        assertEquals(ReservationStatus.CANCELED.name(), body.get("status").asText());
        assertEquals(UserRole.CUSTOMER.name(), body.get("createdBy").asText());
        assertEquals(canceledReservation.createdAt, body.get("createdAt").asText());

        verify(reservationService).cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL);
    }

    @Test
    void shouldReturn200WhenWaiterCancelsReservation() throws Exception {
        when(reservationService.cancelReservation(RESERVATION_ID, WAITER_EMAIL)).thenReturn(canceledReservation());

        var response =
                handler.handle(buildRequest(WAITER_EMAIL), context, pathParams());

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains(ReservationStatus.CANCELED.name()));
        verify(reservationService).cancelReservation(RESERVATION_ID, WAITER_EMAIL);
    }

    @Test
    void shouldReturn404WhenReservationDoesNotExist() throws Exception {
        when(reservationService.cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL))
                .thenThrow(new ItemNotFoundException("Reservation not found"));

        var response =
                handler.handle(buildRequest(CUSTOMER_EMAIL), context, pathParams());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
        verify(reservationService).cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL);
    }

    @Test
    void shouldReturn403WhenCallerIsNotAllowed() throws Exception {
        when(reservationService.cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL))
                .thenThrow(new AccessDeniedException("You are not allowed to cancel this reservation"));

        var response =
                handler.handle(buildRequest(CUSTOMER_EMAIL), context, pathParams());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("You are not allowed to cancel this reservation"));
        verify(reservationService).cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL);
    }

    @Test
    void shouldReturn400WhenReservationIdIsNull() {
        var response = handler.handle(buildRequest(CUSTOMER_EMAIL), context, new HashMap<>());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation ID is required"));
    }

    @Test
    void shouldReturn400WhenServiceThrowsIllegalArgumentException() throws Exception {
        when(reservationService.cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL))
                .thenThrow(new IllegalArgumentException("Cancellation is not allowed less than 30 minutes before reservation time"));

        var response =
                handler.handle(buildRequest(CUSTOMER_EMAIL), context, pathParams());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Cancellation is not allowed less than 30 minutes before reservation time"));
        verify(reservationService).cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL);
    }

    @Test
    void shouldReturn400WhenServiceThrowsIllegalStateException() throws Exception {
        when(reservationService.cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL))
                .thenThrow(new IllegalStateException("Only reservations with status RESERVED can be cancelled"));

        var response =
                handler.handle(buildRequest(CUSTOMER_EMAIL), context, pathParams());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Only reservations with status RESERVED can be cancelled"));
        verify(reservationService).cancelReservation(RESERVATION_ID, CUSTOMER_EMAIL);
    }

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of());

        var response = handler.handle(request, context, pathParams());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenTokenIsMalformed() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer malformed-token"));

        var response = handler.handle(request, context, pathParams());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Failed to parse JWT payload") || response.getBody().contains("Invalid JWT"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldHaveCorsInResponse() {
        var request = buildRequest(CUSTOMER_EMAIL);

        var response = handler.handle(request, context, pathParams());

        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    void shouldReturnDeleteMethod() {
        assertEquals("DELETE", handler.method());
    }

    @Test
    void shouldReturnCorrectPath() {
        assertEquals("/reservations/{id}", handler.path());
    }

    private static APIGatewayProxyRequestEvent buildRequest(String email) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        APIGatewayProxyRequestEvent.ProxyRequestContext ctx = new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of("claims", Map.of("email", email)));
        request.setRequestContext(ctx);

        request.setHeaders(Map.of("Authorization", "Bearer " + buildJwtToken(email)));
        return request;
    }

    private static String buildJwtToken(String email) {
        String role = email.equals(WAITER_EMAIL) ? "WAITER" : "CUSTOMER";
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\",\"cognito:groups\":[\"" + role + "\"]}").getBytes(StandardCharsets.UTF_8));
        return "header." + payload + ".signature";
    }

    private static Map<String, String> pathParams() {
        return Map.of("id", RESERVATION_ID);
    }

    /**
     * Constructs a canceled reservation with start time guaranteedly in the future
     *
     * @return a canceled reservation
     */
    private static Reservation canceledReservation() {
        OffsetDateTime startTime = OffsetDateTime.now(ZoneOffset.UTC).plusHours(2).withMinute(0);
        OffsetDateTime endTime = startTime.plusMinutes(90);
        OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC).plusHours(-24).withMinute(0);

        return new Reservation(
                RESERVATION_ID,
                CUSTOMER_EMAIL,
                WAITER_EMAIL,
                "table-1",
                "loc-1",
                2,
                startTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                endTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                ReservationStatus.CANCELED,
                false,
                UserRole.CUSTOMER,
                createdAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        );
    }

}