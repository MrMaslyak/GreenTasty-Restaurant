package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.reservations.CancelReservationHandler;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
/*
@ExtendWith(MockitoExtension.class)
public class CancelReservationHandlerTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private CancelReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String RESERVATION_ID = "res-test-123";
    private static final String CUSTOMER_EMAIL = "customer@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String FUTURE_START_TIME = "2099-01-01T12:00:00.000Z";
    private static final String PAST_START_TIME = "2000-01-01T12:00:00.000Z";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        lenient().doNothing().when(logger).log(anyString());

        objectMapper = new ObjectMapper();
        handler = new CancelReservationHandler(objectMapper, dynamoDB, TABLE_PREFIX);
    }

    private String buildJwtToken(String email) {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\"}").getBytes());
        return "header." + payload + ".signature";
    }

    private APIGatewayProxyRequestEvent buildRequest(String token) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        return request;
    }

    private static Map<String, AttributeValue> createReservationItem(
            String reservationId,
            String customerId,
            String waiterId,
            String tableId,
            String locationId,
            Integer guestsCount,
            String startTime,
            String endTime,
            ReservationStatus status,
            Boolean isAnonymous,
            String createdBy,
            String createdAt
    ) {
        return Map.ofEntries(
                Map.entry("reservationId", AttributeValue.builder().s(reservationId).build()),
                Map.entry("customerId", AttributeValue.builder().s(customerId).build()),
                Map.entry("waiterId", AttributeValue.builder().s(waiterId).build()),
                Map.entry("tableId", AttributeValue.builder().s(tableId).build()),
                Map.entry("locationId", AttributeValue.builder().s(locationId).build()),
                Map.entry("guestsCount", AttributeValue.builder().n(guestsCount.toString()).build()),
                Map.entry("startTime", AttributeValue.builder().s(startTime).build()),
                Map.entry("endTime", AttributeValue.builder().s(endTime).build()),
                Map.entry("status", AttributeValue.builder().s(status.toString()).build()),
                Map.entry("isAnonymous", AttributeValue.builder().bool(isAnonymous).build()),
                Map.entry("createdBy", AttributeValue.builder().s(createdBy).build()),
                Map.entry("createdAt", AttributeValue.builder().s(createdAt).build())
        );
    }

    private Map<String, AttributeValue> createDefaultReservationItem(String customerEmail, String startTime) {
        return createReservationItem(
                RESERVATION_ID, customerEmail, WAITER_EMAIL,
                "table-1", "loc-1", 2,
                startTime, "2099-01-01T14:00:00.000Z",
                ReservationStatus.RESERVED, false, customerEmail, "2024-01-01T10:00:00.000Z"
        );
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn200WhenCustomerCancelsOwnReservation() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains(ReservationStatus.CANCELED.toString()));
        assertTrue(response.getBody().contains(RESERVATION_ID));
    }

    @Test
    void shouldReturn200WhenWaiterCancelsReservation() {
        String token = buildJwtToken(WAITER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains(ReservationStatus.CANCELED.toString()));
    }

    @Test
    void shouldParseAllFieldsCorrectlyInCancelledResponse() throws JacksonException {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        String body = response.getBody();
        assertTrue(body.contains("\"reservationId\":\"" + RESERVATION_ID + "\""));
        assertTrue(body.contains("\"customerId\":\"" + CUSTOMER_EMAIL + "\""));
        assertTrue(body.contains("\"waiterId\":\"" + WAITER_EMAIL + "\""));
        assertTrue(body.contains("\"tableId\":\"table-1\""));
        assertTrue(body.contains("\"locationId\":\"loc-1\""));
        assertTrue(body.contains("\"guestsCount\":2"));
        assertTrue(body.contains("\"startTime\":\"" + FUTURE_START_TIME + "\""));
        assertTrue(body.contains("\"status\":\"" + ReservationStatus.CANCELED + "\""));
        assertTrue(body.contains("\"createdBy\":\"" + CUSTOMER_EMAIL + "\""));
    }

    @Test
    void shouldReturnAllReservationFieldsInResponse() throws JacksonException {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(200, response.getStatusCode());
        Map<?, ?> body = objectMapper.readValue(response.getBody(), Map.class);
        assertNotNull(body.get("reservationId"));
        assertNotNull(body.get("customerId"));
        assertNotNull(body.get("waiterId"));
        assertNotNull(body.get("tableId"));
        assertNotNull(body.get("locationId"));
        assertNotNull(body.get("guestsCount"));
        assertNotNull(body.get("startTime"));
        assertNotNull(body.get("endTime"));
        assertEquals(ReservationStatus.CANCELED.toString(), body.get("status"));
        assertNotNull(body.get("createdBy"));
        assertNotNull(body.get("createdAt"));
    }

    @Test
    void shouldHaveCorsHeadersInSuccessResponse() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());
        when(dynamoDB.updateItem(any(UpdateItemRequest.class)))
                .thenReturn(UpdateItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    // ===== NOT FOUND 404 =====

    @Test
    void shouldReturn404WhenReservationDoesNotExist() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
    }

    // ===== FORBIDDEN 403 =====

    @Test
    void shouldReturn403WhenCallerIsNeitherCustomerNorWaiter() {
        String token = buildJwtToken("other@example.com");

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, FUTURE_START_TIME)))
                        .build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Access denied"));
    }

    // ===== BAD REQUEST 400 =====

    @Test
    void shouldReturn400WhenCancellingWithin30MinutesOfStartTime() {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        String startTimeWithin30Minutes = LocalDateTime.now().plusMinutes(20).toString();

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(createDefaultReservationItem(CUSTOMER_EMAIL, startTimeWithin30Minutes)))
                        .build());

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Cancellation is not allowed"));
    }

    // ===== UNAUTHORIZED 401 =====

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", RESERVATION_ID));

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
    }

    @Test
    void shouldReturn401WhenHeadersAreNull() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(null);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", RESERVATION_ID));

        assertEquals(401, response.getStatusCode());
    }

    @Test
    void shouldReturn400WhenDynamoDbThrowsException() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
    }

    @Test
    void shouldReturn400WhenDynamoDbThrowsRuntimeException() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new IllegalStateException("Unexpected state"));

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
    }

    // ===== CORS =====

    @Test
    void shouldHaveCorsHeadersInErrorResponse() {
        String token = buildJwtToken(CUSTOMER_EMAIL);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token), context, Map.of("id", RESERVATION_ID));

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
    }

    // ===== METHOD & PATH =====

    @Test
    void shouldReturnDeleteMethod() {
        assertEquals("DELETE", handler.method());
    }

    @Test
    void shouldReturnCorrectPath() {
        assertEquals("/reservations/{id}", handler.path());
    }
}
*/