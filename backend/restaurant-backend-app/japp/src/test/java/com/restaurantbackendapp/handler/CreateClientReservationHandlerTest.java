package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.CreateClientReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.request.ReservationClientRequest;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatcher;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateClientReservationHandlerTest {

    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String LOCATION_ID = "loc-1";
    private static final String TABLE_NUMBER = "5";
    private static final String GUESTS_NUMBER = "2";

    @Mock
    private Context context;

    @Mock
    LambdaLogger lambdaLogger;

    @Mock
    private ReservationService reservationService;

    @Mock
    private ReservationSchedulerService reservationSchedulerService;

    private CreateClientReservationHandler handler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
        objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        handler = new CreateClientReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withBody(objectMapper.writeValueAsString(req));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenJwtPayloadCannotBeParsed() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = buildRequest("invalid.token.here", req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Failed to parse JWT payload"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() {
        String token = buildJwtToken();
        String body = "{\"locationId\":\"loc-1\",\"tableNumber\":\"5\",\"date\":\"" + futureDate(7)
                + "\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\",\"unknownField\":\"oops\"}";

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHeaders(Map.of("Authorization", "Bearer " + token))
                .withBody(body);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Unknown field"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldThrowRuntimeExceptionWhenJsonIsMalformed() {
        String token = buildJwtToken();
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHeaders(Map.of("Authorization", "Bearer " + token))
                .withBody("{invalid json}");

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> handler.handle(request, context, Map.of()));

        assertNotNull(error.getCause());
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn200AndDelegateToService() throws Exception {
        String date = futureDate(7);
        ReservationClientRequest req = validRequest(date);
        APIGatewayProxyRequestEvent request = buildRequest(buildJwtToken(), req);

        CreateReservationResponse serviceResponse = new CreateReservationResponse(
                "res-123",
                CUSTOMER_EMAIL,
                "waiter@example.com",
                "table-1",
                date,
                "12:00-13:30",
                2,
                ReservationStatus.RESERVED
        );

        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req))))
                .thenReturn(serviceResponse);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        JsonNode body = objectMapper.readTree(response.getBody());
        assertEquals("res-123", body.get("reservationId").asText());
        assertEquals(CUSTOMER_EMAIL, body.get("customerId").asText());
        assertEquals("RESERVED", body.get("status").asText());
        verify(reservationService).createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req)));
    }

    @Test
    void shouldMapItemNotFoundExceptionTo404() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(5));
        APIGatewayProxyRequestEvent request = buildRequest(buildJwtToken(), req);

        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req))))
                .thenThrow(new ItemNotFoundException("Table not found"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    @Test
    void shouldMapInvalidTokenExceptionTo401() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(3));
        APIGatewayProxyRequestEvent request = buildRequest(buildJwtToken(), req);

        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req))))
                .thenThrow(new InvalidTokenException("Unauthorized"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }

    @Test
    void shouldMapIllegalArgumentExceptionTo400() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(2));
        APIGatewayProxyRequestEvent request = buildRequest(buildJwtToken(), req);

        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req))))
                .thenThrow(new IllegalArgumentException("Missing required fields in reservation request"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldMapIllegalStateExceptionTo409() throws Exception {
        ReservationClientRequest req = validRequest(futureDate(1));
        APIGatewayProxyRequestEvent request = buildRequest(buildJwtToken(), req);

        when(reservationService.createReservationByCustomer(eq(CUSTOMER_EMAIL), argThat(matchesRequest(req))))
                .thenThrow(new IllegalStateException("This table is already booked for the selected time"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("already booked"));
    }

    @Test
    void shouldHavePostMethod() {
        assertEquals("POST", handler.method());
    }

    @Test
    void shouldHaveCorrectPath() {
        assertEquals("/bookings/client", handler.path());
    }

    @Test
    void shouldReturn401WhenCustomerIdIsMissingFromToken() throws Exception {
        // Build a token that has the role but NO email claim
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"cognito:groups\":[\"CUSTOMER\"]}".getBytes());
        String jwt = "header." + payload + ".signature";

        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = buildRequest(jwt, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized") || response.getBody().contains("No email claim"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn401WhenCustomerIdIsEmpty() throws Exception {
        // Build a token with an empty email string
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"\", \"cognito:groups\":[\"CUSTOMER\"]}").getBytes());
        String jwt = "header." + payload + ".signature";

        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = buildRequest(jwt, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }

    @Test
    void shouldReturn403WhenUserRoleIsWaiter() throws Exception {
        // Build a token specifically for a WAITER
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"waiter@example.com\", \"cognito:groups\":[\"WAITER\"]}").getBytes());
        String jwt = "header." + payload + ".signature";

        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = buildRequest(jwt, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Only customer can access this endpoint"));
        verifyNoInteractions(reservationService);
    }

    @Test
    void shouldReturn403WhenUserRoleIsAdmin() throws Exception {
        // Build a token specifically for an ADMIN
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"admin@example.com\", \"cognito:groups\":[\"ADMIN\"]}").getBytes());
        String jwt = "header." + payload + ".signature";

        ReservationClientRequest req = validRequest(futureDate(7));
        APIGatewayProxyRequestEvent request = buildRequest(jwt, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(403, response.getStatusCode());
        verifyNoInteractions(reservationService);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private static String buildJwtToken() {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + CUSTOMER_EMAIL
                        + "\",\"cognito:groups\":[\"CUSTOMER\"]}").getBytes());
        return "header." + payload + ".signature";
    }

    private APIGatewayProxyRequestEvent buildRequest(String token, ReservationClientRequest req) throws Exception {
        return new APIGatewayProxyRequestEvent()
                .withHeaders(Map.of("Authorization", "Bearer " + token))
                .withBody(objectMapper.writeValueAsString(req));
    }

    private static ReservationClientRequest validRequest(String date) {
        return new ReservationClientRequest(LOCATION_ID, TABLE_NUMBER, date, GUESTS_NUMBER, "12:00", "13:30");
    }

    private static String futureDate(int daysAhead) {
        return LocalDate.now().plusDays(daysAhead).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    private static ArgumentMatcher<ReservationClientRequest> matchesRequest(ReservationClientRequest expected) {
        return actual -> actual != null
                && expected.locationId.equals(actual.locationId)
                && expected.tableNumber.equals(actual.tableNumber)
                && expected.date.equals(actual.date)
                && expected.guestsNumber.equals(actual.guestsNumber)
                && expected.timeFrom.equals(actual.timeFrom)
                && expected.timeTo.equals(actual.timeTo);
    }
}
