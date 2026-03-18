package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.util.RestaurantConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
/*
@ExtendWith(MockitoExtension.class)
class UpdateReservationHandlerTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private UpdateReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String RESERVATION_ID = "res-test-123";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String TABLE_ID = "table-1";
    private static final String LOCATION_ID = "loc-1";

    // A future date/time well beyond 30-minute window
    private static final String FUTURE_START = "2099-01-01T12:00:00Z";
    private static final String FUTURE_END = "2099-01-01T13:30:00Z";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        lenient().doNothing().when(logger).log(anyString());
        objectMapper = new ObjectMapper();
        handler = new UpdateReservationHandler(TABLE_PREFIX, objectMapper, dynamoDB);
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private APIGatewayProxyRequestEvent buildRequest(String callerEmail, String body) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Simulate API Gateway authorizer claims
        APIGatewayProxyRequestEvent.ProxyRequestContext ctx =
                new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of("claims", Map.of("email", callerEmail)));
        request.setRequestContext(ctx);

        request.setBody(body);
        return request;
    }

    private Map<String, AttributeValue> createReservationItem(
            String customerId, String waiterId, String startTime, String endTime, ReservationStatus status) {
        return Map.ofEntries(
                Map.entry("reservationId", AttributeValue.builder().s(RESERVATION_ID).build()),
                Map.entry("customerId", AttributeValue.builder().s(customerId).build()),
                Map.entry("waiterId", AttributeValue.builder().s(waiterId).build()),
                Map.entry("tableId", AttributeValue.builder().s(TABLE_ID).build()),
                Map.entry("locationId", AttributeValue.builder().s(LOCATION_ID).build()),
                Map.entry("guestsCount", AttributeValue.builder().n("2").build()),
                Map.entry("startTime", AttributeValue.builder().s(startTime).build()),
                Map.entry("endTime", AttributeValue.builder().s(endTime).build()),
                Map.entry("status", AttributeValue.builder().s(status.toString()).build()),
                Map.entry("isAnonymous", AttributeValue.builder().bool(false).build()),
                Map.entry("createdBy", AttributeValue.builder().s(customerId).build()),
                Map.entry("createdAt", AttributeValue.builder().s("2024-01-01T10:00:00Z").build())
        );
    }

    private void mockFetchReservation(Map<String, AttributeValue> item) {
        // 1. Mock the Reservation fetch
        GetItemResponse reservationResponse = item != null
                ? GetItemResponse.builder().item(item).build()
                : GetItemResponse.builder().build();

        lenient().when(dynamoDB.getItem(argThat((GetItemRequest req) ->
                        req != null && req.tableName() != null && req.tableName().endsWith("-Reservations"))))
                .thenReturn(reservationResponse);

        // 2. Mock the Table fetch (Provides capacity for the handler check)
        Map<String, AttributeValue> tableItem = Map.of(
                "tableId", AttributeValue.builder().s(TABLE_ID).build(),
                "locationId", AttributeValue.builder().s(LOCATION_ID).build(),
                "capacity", AttributeValue.builder().n("10").build(),
                "tableNumber", AttributeValue.builder().n("5").build()
        );
        lenient().when(dynamoDB.getItem(argThat((GetItemRequest req) ->
                        req != null && req.tableName() != null && req.tableName().endsWith("-Tables"))))
                .thenReturn(GetItemResponse.builder().item(tableItem).build());

        // 3. Mock the Location fetch (Provides the address for the response)
        Map<String, AttributeValue> locationItem = Map.of(
                "locationId", AttributeValue.builder().s(LOCATION_ID).build(),
                "address", AttributeValue.builder().s("123 Main St").build()
        );
        lenient().when(dynamoDB.getItem(argThat((GetItemRequest req) ->
                        req != null && req.tableName() != null && req.tableName().endsWith("-Locations"))))
                .thenReturn(GetItemResponse.builder().item(locationItem).build());
    }

    private void mockNoConflicts() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());
    }

    private void mockUpdateSuccess() {
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());
    }

    // ── SUCCESS ────────────────────────────────────────────────────────────────

    @Test
    void shouldReturn200WhenCustomerUpdatesOwnReservation() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();
        mockUpdateSuccess();

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"3\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void shouldReturn200WhenWaiterUpdatesReservation() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();
        mockUpdateSuccess();

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"4\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(WAITER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldReturnUpdatedFieldsInResponse() throws Exception {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();
        mockUpdateSuccess();

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"5\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        Map<?, ?> responseBody = objectMapper.readValue(response.getBody(), Map.class);
        assertNotNull(responseBody.get("reservationId"));
        assertNotNull(responseBody.get("customerId"));
        assertNotNull(responseBody.get("waiterId"));
        assertNotNull(responseBody.get("tableId"));
        assertEquals(5, responseBody.get("guests"));
    }

    @Test
    void shouldUseExistingValuesWhenPartialBodyProvided() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();
        mockUpdateSuccess();

        // Only updating guests, keeping date/time from existing reservation
        String body = "{\"guestsNumber\":\"3\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldHaveCorsHeadersInSuccessResponse() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();
        mockUpdateSuccess();

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    void shouldReturn400WhenReservationIdIsNullInPathParams() {
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of()); // no "id" key → null

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation ID is required"));
    }

    @Test
    void shouldReturn400WhenReservationIdIsEmpty() {
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", ""));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation ID is required"));
    }

    @Test
    void shouldReturn401WhenAuthorizerClaimsAreMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        APIGatewayProxyRequestEvent.ProxyRequestContext ctx =
                new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of()); // no claims, no sub
        request.setRequestContext(ctx);
        request.setBody("{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\"}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", RESERVATION_ID));

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }

    // ── 404 NOT FOUND ──────────────────────────────────────────────────────────

    @Test
    void shouldReturn404WhenReservationDoesNotExist() {
        mockFetchReservation(null);

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
    }

    @Test
    void shouldReturn404WhenTableDoesNotExist() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();

        // Override the table mock (set by mockFetchReservation) to return no item
        when(dynamoDB.getItem(argThat((GetItemRequest req) ->
                req != null && req.tableName() != null && req.tableName().endsWith("-Tables"))))
                .thenReturn(GetItemResponse.builder().build());

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    // ── 403 FORBIDDEN ──────────────────────────────────────────────────────────

    @Test
    void shouldReturn403WhenCallerIsNeitherCustomerNorWaiter() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest("other@example.com", body), context, Map.of("id", RESERVATION_ID));

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Access denied"));
    }

    // ── 400 BAD REQUEST ────────────────────────────────────────────────────────

    @Test
    void shouldReturn400WhenModificationIsWithin30MinutesOfStartTime() {
        var dateTimeStart = LocalDateTime.now().plusMinutes(30);
        var dateTimeEnd = dateTimeStart.plusMinutes(RestaurantConstants.TIME_TO_EAT_MIN);
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, dateTimeStart.toString(), dateTimeEnd.toString(), ReservationStatus.RESERVED));

        String dateStartStr = dateTimeStart.toLocalDate().toString();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm");

        String pastStartTime = formatter.format(dateTimeStart.toLocalTime());
        String pastEndTime = formatter.format(dateTimeEnd.toLocalTime());

        var body = String.format("{\"date\":\"%s\",\"timeFrom\":\"%s\",\"timeTo\":\"%s\",\"guestsNumber\":\"2\"}", dateStartStr, pastStartTime, pastEndTime);
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Modification is not allowed less than 30 minutes before reservation time"));
    }

    @Test
    void shouldReturn400WhenReservationStatusIsNotReserved() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.CANCELED));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Only reservations with status " + ReservationStatus.RESERVED + " can be modified"));
    }

    @Test
    void shouldReturn400WhenGuestsExceedTableCapacity() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts();

        // Override the table mock to have capacity = 2
        Map<String, AttributeValue> smallTableItem = Map.of(
                "tableId", AttributeValue.builder().s(TABLE_ID).build(),
                "locationId", AttributeValue.builder().s(LOCATION_ID).build(),
                "capacity", AttributeValue.builder().n("2").build(),
                "tableNumber", AttributeValue.builder().n("5").build()
        );
        when(dynamoDB.getItem(argThat((GetItemRequest req) ->
                req != null && req.tableName() != null && req.tableName().endsWith("-Tables"))))
                .thenReturn(GetItemResponse.builder().item(smallTableItem).build());

        // 5 guests > capacity of 2
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"5\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Table capacity is not enough for the selected guests"));
    }

    @Test
    void shouldReturn400WhenTimeFromHasInvalidFormat() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"not-a-time\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("timeFrom must be in a valid HH:mm format."));
    }

    @Test
    void shouldReturn400WhenTimeFromIsBeforeOpeningHours() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // 09:00 is before opening time 10:00
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"09:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation start time cannot be before opening hours (10:00)."));
    }

    @Test
    void shouldReturn400WhenTimeFromIsMidnight() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // 00:00 is the extreme edge case — far before opening time
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"00:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation start time cannot be before opening hours (10:00)."));
    }

    @Test
    void shouldReturn400WhenTimeToPastClosingHours() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // 21:00 + 90 min = 22:30, which is after closing time 22:00
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"21:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation duration exceeds closing time (22:00)."));
    }

    @Test
    void shouldReturn400WhenTimeToWrapsAroundMidnight() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // 23:00 + 90 min = 00:30 (next day), timeTo.isBefore(timeFrom) = true
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"23:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation duration exceeds closing time (22:00)."));
    }

    @Test
    void shouldReturn400WhenGuestsCountIsZero() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"guestsNumber\":\"0\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests count must be a positive number."));
    }

    @Test
    void shouldReturn400WhenGuestsCountIsNotANumber() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"guestsNumber\":\"abc\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests count must be a valid number."));
    }

    @Test
    void shouldReturn400WhenGuestsCountIsDecimal() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // "2.5" passes as a string but Integer.parseInt throws NumberFormatException
        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"guestsNumber\":\"2.5\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests count must be a valid number."));
    }

    // ── 409 CONFLICT ───────────────────────────────────────────────────────────

    @Test
    void shouldReturn409WhenTableIsAlreadyBookedForSelectedTime() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));

        // Conflicting reservation on the same table at the same time
        Map<String, AttributeValue> conflicting = Map.of(
                "reservationId", AttributeValue.builder().s("other-res-456").build(),
                "tableId", AttributeValue.builder().s(TABLE_ID).build(),
                "startTime", AttributeValue.builder().s(FUTURE_START).build(),
                "endTime", AttributeValue.builder().s(FUTURE_END).build(),
                "status", AttributeValue.builder().s(ReservationStatus.RESERVED.toString()).build()
        );
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(conflicting)).build());

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldNotConflictWithItsOwnReservation() {
        mockFetchReservation(createReservationItem(CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START, FUTURE_END, ReservationStatus.RESERVED));
        mockNoConflicts(); // scan returns empty — self excluded by filter
        mockUpdateSuccess();

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
    }

    // ── CORS on errors ─────────────────────────────────────────────────────────

    @Test
    void shouldHaveCorsHeadersInErrorResponse() {
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        String body = "{\"date\":\"2099-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", RESERVATION_ID));

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
    }

    // ── METHOD & PATH ──────────────────────────────────────────────────────────

    @Test
    void shouldReturnPatchMethod() {
        assertEquals("PATCH", handler.method());
    }

    @Test
    void shouldReturnCorrectPath() {
        assertEquals("/reservations/{id}", handler.path());
    }
}*/
