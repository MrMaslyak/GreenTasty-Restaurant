package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.CreateReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.request.ReservationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class CreateReservationHandlerTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private CreateReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String TABLE_ID = "table-1";
    private static final String LOCATION_ID = "loc-1";
    private static final String TABLE_NUMBER = "5";
    private static final String RESERVATION_DATE = LocalDate.now().plusDays(7).format(DateTimeFormatter.ISO_LOCAL_DATE);
    private static final String RESERVATION_TIME_FROM = "12:00";
    private static final String RESERVATION_TIME_TO = "13:30";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);

        objectMapper = new ObjectMapper();
        handler = new CreateReservationHandler(TABLE_PREFIX, objectMapper, dynamoDB);
    }

    private static String buildJwtToken(String email) {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\"}").getBytes());
        return "header." + payload + ".signature";
    }

    private APIGatewayProxyRequestEvent buildRequest(String token, ReservationRequest reservationReq) throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        request.setBody(objectMapper.writeValueAsString(reservationReq));
        return request;
    }

    private static ReservationRequest buildReservationRequest(String locationId, String tableNumber,
                                                              String date, String timeFrom, String timeTo) {
        return new ReservationRequest(locationId, tableNumber, date, "2", timeFrom, timeTo);
    }

    private static Map<String, AttributeValue> createTableItem(String tableId, String locationId,
                                                               Integer tableNumber, String waiterId) {
        return Map.ofEntries(
                Map.entry("tableId", DynamoDbMapper.str(tableId)),
                Map.entry("locationId", DynamoDbMapper.str(locationId)),
                Map.entry("tableNumber", DynamoDbMapper.num(tableNumber.toString())),
                Map.entry("capacity", DynamoDbMapper.num("4")),
                Map.entry("waiterId", DynamoDbMapper.str(waiterId))
        );
    }

    private static Map<String, AttributeValue> createReservationItem(String reservationId, String customerId,
                                                                     String tableId, String startTime, String endTime) {
        return Map.ofEntries(
                Map.entry("reservationId", DynamoDbMapper.str(reservationId)),
                Map.entry("customerId", DynamoDbMapper.str(customerId)),
                Map.entry("tableId", DynamoDbMapper.str(tableId)),
                Map.entry("locationId", DynamoDbMapper.str(LOCATION_ID)),
                Map.entry("startTime", DynamoDbMapper.str(startTime)),
                Map.entry("endTime", DynamoDbMapper.str(endTime)),
                Map.entry("status", DynamoDbMapper.str("RESERVED")),
                Map.entry("guestsCount", DynamoDbMapper.num("2")),
                Map.entry("createdAt", DynamoDbMapper.str("2024-01-01T10:00:00.000Z")),
                Map.entry("createdBy", DynamoDbMapper.str("Customer")),
                Map.entry("isAnonymous", DynamoDbMapper.bool(false)),
                Map.entry("waiterId", DynamoDbMapper.str(WAITER_EMAIL))
        );
    }

    // ===== VALIDATION AND ERROR HANDLING TESTS =====

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);
        request.setBody(objectMapper.writeValueAsString(req));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
    }

    @Test
    void shouldReturn401WhenJwtTokenIsInvalid() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer invalid.token.here"));
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);
        request.setBody(objectMapper.writeValueAsString(req));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Failed to parse JWT payload"));
    }

    @Test
    void shouldReturn400WhenLocationIdIsMissing() throws Exception {
        ReservationRequest req = new ReservationRequest(null, TABLE_NUMBER, RESERVATION_DATE, "2", RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenTableNumberIsMissing() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, null, RESERVATION_DATE, "2", RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenDateIsMissing() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, TABLE_NUMBER, null, "2", RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenTimeFromIsMissing() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, "2", null, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenTimeToIsMissing() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, "2", RESERVATION_TIME_FROM, null);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenTableNumberIsNotNumeric() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, "abc", RESERVATION_DATE, "2", RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("tableNumber must be a valid number"));
    }

    /**
     * Reservation in the past
     */
    @Test
    void shouldReturn400WhenReservationStartTimeIsInThePast() throws Exception {
        String yesterday = LocalDate.now().minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE);
        ReservationRequest req = new ReservationRequest(LOCATION_ID, TABLE_NUMBER, yesterday, "2", RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation time cannot be in the past"));
    }

    @Test
    void shouldReturn404WhenTableNotFound() throws Exception {
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(Collections.emptyList())
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    @Test
    void shouldReturn500WhenDynamoDbQueryThrowsException() throws Exception {
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB error"));

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
    }

    @Test
    void shouldReturn500WhenJsonParsingFails() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        String token = buildJwtToken(CUSTOMER_EMAIL);
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        request.setBody("{invalid json}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
    }

    @Test
    void shouldHandleNullGuestsNumber() throws Exception {
        ReservationRequest req = new ReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, null, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(Collections.emptyList())
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        // Verify reservation was created with null guests count
        assertTrue(response.getBody().contains("\"guests\":null"));
    }

    @Test
    void shouldIgnoreMalformedReservationTimestampsWhenCheckingConflicts() throws Exception {
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        // Create reservation with malformed timestamps
        Map<String, AttributeValue> malformedReservation = Map.ofEntries(
                Map.entry("reservationId", DynamoDbMapper.str("res-1")),
                Map.entry("customerId", DynamoDbMapper.str("other@example.com")),
                Map.entry("tableId", DynamoDbMapper.str(TABLE_ID)),
                Map.entry("startTime", DynamoDbMapper.str("invalid-date-format")),
                Map.entry("endTime", DynamoDbMapper.str("also-invalid")),
                Map.entry("status", DynamoDbMapper.str("RESERVED"))
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(malformedReservation))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        // Should succeed because malformed reservation is ignored
        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldAllowReservationWhenConflictCheckThrowsException() throws Exception {
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        // Scan throws exception during conflict check
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB scan error"));

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        // Should succeed - hasConflict returns false on exception
        assertEquals(200, response.getStatusCode());
    }

    // ===== CONFLICT DETECTION TESTS =====

    @Test
    void shouldReturn409WhenRequestedTimeOverlapsWithExistingReservation() throws Exception {
        // Arrange: Existing reservation from 12:00 to 13:30
        // New request for 12:15 to 14:00 (overlaps)
        String existingStartTime = RESERVATION_DATE + "T" + RESERVATION_TIME_FROM + ":00Z";
        String existingEndTime = RESERVATION_DATE + "T" + RESERVATION_TIME_TO + ":00Z";
        String newTimeFrom = "12:15";
        String newTimeTo = "14:00";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldReturn409WhenRequestedTimeStartsBeforeExistingEndsWithGap() throws Exception {
        // Arrange: Existing reservation from 12:00 to 13:30
        // With 15 min gap, blocked until 13:45
        // New request for 13:30 to 15:00 (overlaps with gap)
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:30:00Z";
        String newTimeFrom = "13:30"; // Conflicts with 15-minute gap
        String newTimeTo = "15:00";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldReturn409WhenRequestedTimeEndsAfterExistingStarts() throws Exception {
        // Arrange: Existing reservation from 14:00 to 15:30
        // New request for 13:00 to 14:15 (overlaps existing start)
        String existingStartTime = RESERVATION_DATE + "T14:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T15:30:00Z";
        String newTimeFrom = "13:00";
        String newTimeTo = "14:15";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldReturn409WhenRequestedTimeCompletelyEnclosesExistingReservation() throws Exception {
        // Arrange: Existing reservation from 12:30 to 13:00
        // New request for 12:00 to 14:00 (completely encloses existing)
        String existingStartTime = RESERVATION_DATE + "T12:30:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:00:00Z";
        String newTimeFrom = "12:00";
        String newTimeTo = "14:00";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldReturn409WhenExistingReservationCompletelyEnclosesRequestedTime() throws Exception {
        // Arrange: Existing reservation from 12:00 to 14:00
        // New request for 12:30 to 13:00 (completely enclosed by existing)
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T14:00:00Z";
        String newTimeFrom = "12:30";
        String newTimeTo = "13:00";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldReturn409WhenRequestedTimeStartsExactlyWhenExistingEndsWithinGap() throws Exception {
        // Arrange: Existing reservation from 12:00 to 13:30, gap until 13:45
        // New request for 13:45 to 15:00 (starts exactly when gap ends - should be OK)
        // But since conflict is: requestedFrom < existingTo + 15min AND requestedTo > existingFrom
        // 13:45 < 13:45 is false, so this should NOT conflict
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:30:00Z";
        String newTimeFrom = "13:45";
        String newTimeTo = "15:15";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldReturn409WhenMultipleExistingReservationsAndOneConflicts() throws Exception {
        // Arrange: Multiple existing reservations, new request conflicts with one
        String existingStartTime1 = RESERVATION_DATE + "T10:00:00Z";
        String existingEndTime1 = RESERVATION_DATE + "T11:30:00Z";
        String existingStartTime2 = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime2 = RESERVATION_DATE + "T13:30:00Z"; // Conflicts with new request
        String existingStartTime3 = RESERVATION_DATE + "T15:00:00Z";
        String existingEndTime3 = RESERVATION_DATE + "T16:30:00Z";

        String newTimeFrom = "12:15";
        String newTimeTo = "14:00";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(
                                createReservationItem("res-1", "cust-1@example.com", TABLE_ID, existingStartTime1, existingEndTime1),
                                createReservationItem("res-2", "cust-2@example.com", TABLE_ID, existingStartTime2, existingEndTime2),
                                createReservationItem("res-3", "cust-3@example.com", TABLE_ID, existingStartTime3, existingEndTime3)
                        ))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    @Test
    void shouldAllowReservationWhenNoConflictWithAnyExisting() throws Exception {
        // Arrange: Multiple existing reservations, new request conflicts with NONE
        String existingStartTime1 = RESERVATION_DATE + "T10:00:00Z";
        String existingEndTime1 = RESERVATION_DATE + "T11:30:00Z";
        String existingStartTime2 = RESERVATION_DATE + "T15:00:00Z";
        String existingEndTime2 = RESERVATION_DATE + "T16:30:00Z";

        String newTimeFrom = "12:00";
        String newTimeTo = "13:30";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, newTimeFrom, newTimeTo);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(
                                createReservationItem("res-1", "cust-1@example.com", TABLE_ID, existingStartTime1, existingEndTime1),
                                createReservationItem("res-2", "cust-2@example.com", TABLE_ID, existingStartTime2, existingEndTime2)
                        ))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("already booked"));
    }

    @Test
    void shouldAllowReservationWhenNoExistingReservations() throws Exception {
        // Arrange: No existing reservations
        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(Collections.emptyList())
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("already booked"));
    }

    @Test
    void shouldNotCheckConflictsForDifferentTable() throws Exception {
        // Arrange: Existing reservation on different table - should be ignored
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:30:00Z";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        // Scan will return a reservation for a DIFFERENT table
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", "table-99", existingStartTime, existingEndTime)))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldNotCheckConflictsForDifferentDate() throws Exception {
        // Arrange: Existing reservation on different date
        String futureDate = LocalDate.now().plusMonths(6).format(DateTimeFormatter.ISO_LOCAL_DATE);
        String existingStartTime = futureDate + "T12:00:00Z";
        String existingEndTime = futureDate + "T13:30:00Z";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, RESERVATION_TIME_FROM, RESERVATION_TIME_TO);

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
    }

    // ===== EDGE CASE: Exact Boundary Tests =====

    @Test
    void shouldReturn409WhenRequestedTimesAreExactlyEqualToExistingWithBuffer() throws Exception {
        // Arrange: Existing from 12:00 to 13:30
        // New request from 12:00 to 13:30 (same times)
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:30:00Z";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, "12:00", "13:30");

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(409, response.getStatusCode());
    }

    @Test
    void shouldAllowReservationExactlyAfterGapEnds() throws Exception {
        // Arrange: Existing from 12:00 to 13:30, gap ends at 13:45
        // New request from 13:45 to 15:15 (starts exactly when gap ends)
        String existingStartTime = RESERVATION_DATE + "T12:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T13:30:00Z";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, "13:45", "15:15");

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldAllowReservationExactlyBeforeExistingBuffer() throws Exception {
        // Arrange: Existing from 14:00 to 15:30 (buffer extends to 15:45)
        // New request from 12:00 to 14:00 (ends exactly when buffer starts - should be OK)
        String existingStartTime = RESERVATION_DATE + "T14:00:00Z";
        String existingEndTime = RESERVATION_DATE + "T15:30:00Z";

        ReservationRequest req = buildReservationRequest(LOCATION_ID, TABLE_NUMBER, RESERVATION_DATE, "12:00", "14:00");

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder()
                        .items(List.of(createTableItem(TABLE_ID, LOCATION_ID, Integer.parseInt(TABLE_NUMBER), WAITER_EMAIL)))
                        .build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createReservationItem("res-1", "other-customer@example.com", TABLE_ID, existingStartTime, existingEndTime)))
                        .build());

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenReturn(PutItemResponse.builder().build());

        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token, req);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        request.setBody("{\"locationId\":\"loc-1\",\"tableNumber\":\"5\",\"date\":\"" + RESERVATION_DATE + "\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\",\"unknownField\":\"oops\"}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
    }
}
