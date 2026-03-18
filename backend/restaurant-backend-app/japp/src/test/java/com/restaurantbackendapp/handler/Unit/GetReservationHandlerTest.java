package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.reservations.GetReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
/*
@ExtendWith(MockitoExtension.class)
@DisplayName("GetReservationHandler Unit Tests")
public class GetReservationHandlerTest {

    private static final String TABLE_PREFIX = "test";
    private static final String TEST_EMAIL   = "user@example.com";
    private static final String TEST_TOKEN   = "Bearer valid.jwt.token";

    private static final String TBL_RESERVATIONS = TABLE_PREFIX + "-Reservations";
    private static final String TBL_ORDERS       = TABLE_PREFIX + "-Orders";
    private static final String TBL_FEEDBACK      = TABLE_PREFIX + "-Feedback";
    private static final String TBL_LOCATIONS     = TABLE_PREFIX + "-Locations";
    private static final String TBL_TABLES        = TABLE_PREFIX + "-Tables";

    @Mock private DynamoDbClient dynamoDB;
    @Mock private Context        context;
    @Mock private LambdaLogger   lambdaLogger;

    private ObjectMapper         objectMapper;
    private GetReservationHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
        objectMapper = new ObjectMapper();
        handler = new GetReservationHandler(objectMapper, dynamoDB, TABLE_PREFIX);
    }

    // ─── helpers ────────────────────────────────────────────────────────────────

    /**
     * Registers a single thenAnswer on dynamoDB.scan() that dispatches to the
     * correct stub based on the table name. This avoids the NPE that occurs when
     * Mockito evaluates argThat lambdas against unexpected argument types / nulls.
     *
     * @param reservationItems items to return for the Reservations table scan
     * @param orderItems       items to return for the Orders table scan
     * @param feedbackItems    items to return for the Feedback table scan
     * @param locationItems    items to return for the Locations table scan
     * @param tableItems       items to return for the Tables table scan
     *//*
    private void stubScans(List<Map<String, AttributeValue>> reservationItems,
                           List<Map<String, AttributeValue>> orderItems,
                           List<Map<String, AttributeValue>> feedbackItems,
                           List<Map<String, AttributeValue>> locationItems,
                           List<Map<String, AttributeValue>> tableItems) {
        when(dynamoDB.scan(any(ScanRequest.class))).thenAnswer(inv -> {
            ScanRequest req = inv.getArgument(0);
            String table = req.tableName();
            if (TBL_RESERVATIONS.equals(table)) {
                return ScanResponse.builder().items(reservationItems).build();
            } else if (TBL_ORDERS.equals(table)) {
                return ScanResponse.builder().items(orderItems).build();
            } else if (TBL_FEEDBACK.equals(table)) {
                return ScanResponse.builder().items(feedbackItems).build();
            } else if (TBL_LOCATIONS.equals(table)) {
                return ScanResponse.builder().items(locationItems).build();
            } else if (TBL_TABLES.equals(table)) {
                return ScanResponse.builder().items(tableItems).build();
            }
            return ScanResponse.builder().items(List.of()).build();
        });
    }

    private APIGatewayProxyRequestEvent buildRequestWithToken(String token) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", token));
        return request;
    }

    private Map<String, AttributeValue> createReservationItem(String reservationId, String customerId,
                                                              String locationId, String tableId, String waiterId,
                                                              ReservationStatus status, String startTime,
                                                              String endTime, int guestsCount) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", DynamoDbMapper.str(reservationId));
        item.put("customerId",    DynamoDbMapper.str(customerId));
        item.put("locationId",    DynamoDbMapper.str(locationId));
        item.put("tableId",       DynamoDbMapper.str(tableId));
        item.put("waiterId",      DynamoDbMapper.str(waiterId));
        item.put("status",        DynamoDbMapper.str(status.toString()));
        item.put("startTime",     DynamoDbMapper.str(startTime));
        item.put("endTime",       DynamoDbMapper.str(endTime));
        item.put("guestsCount",   DynamoDbMapper.num(String.valueOf(guestsCount)));
        return item;
    }

    private Map<String, AttributeValue> createOrderItem(String orderId, String reservationId) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("orderId",       DynamoDbMapper.str(orderId));
        item.put("reservationId", DynamoDbMapper.str(reservationId));
        return item;
    }

    private Map<String, AttributeValue> createFeedbackItem(String feedbackId, String reservationId,
                                                           String locationId, String comment, int rating,
                                                           String firstName, String lastName,
                                                           boolean isAnonymous, boolean isModerated,
                                                           String type) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId",    DynamoDbMapper.str(feedbackId));
        item.put("reservationId", DynamoDbMapper.str(reservationId));
        item.put("locationId",    DynamoDbMapper.str(locationId));
        item.put("comment",       DynamoDbMapper.str(comment));
        item.put("rating",        DynamoDbMapper.num(String.valueOf(rating)));
        item.put("firstName",     DynamoDbMapper.str(firstName));
        item.put("lastName",      DynamoDbMapper.str(lastName));
        item.put("isAnonymous",   AttributeValue.builder().bool(isAnonymous).build());
        item.put("isModerated",   AttributeValue.builder().bool(isModerated).build());
        item.put("type",          DynamoDbMapper.str(type));
        item.put("createdAt",     DynamoDbMapper.str("2026-05-01T10:00:00"));
        return item;
    }

    private Map<String, AttributeValue> createLocationItem(String locationId, String address) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("address",    DynamoDbMapper.str(address));
        return item;
    }

    private Map<String, AttributeValue> createTableItem(String tableId, int tableNumber) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("tableId",      DynamoDbMapper.str(tableId));
        item.put("tableNumber",  DynamoDbMapper.num(String.valueOf(tableNumber)));
        return item;
    }

    private ReservationDetailResponse[] parseReservationsResponse(String body) {
        try {
            // Tell Jackson to expect a map containing the "reservations" array
            Map<String, ReservationDetailResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, ReservationDetailResponse[]>>() {}
            );

            // Extract and return just the array
            return responseMap.get("reservations");

        } catch (Exception e) {
            fail("Failed to parse reservations response: " + e.getMessage());
            return new ReservationDetailResponse[0]; // Prevents NullPointerExceptions in your assertions
        }
    }

    // ─── HAPPY PATH ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 200 with reservation details for authenticated user")
    void shouldReturn200WithReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                            ReservationStatus.RESERVED, "2026-06-01T10:00:00", "2026-06-01T11:30:00", 2)),
                    List.of(createOrderItem("order-001", "res-001")),
                    List.of(),
                    List.of(createLocationItem("loc-1", "123 Main St")),
                    List.of(createTableItem("table-1", 1))
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));

        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals(1, reservations.length);
            assertEquals("res-001",            reservations[0].reservationId());
            assertEquals(ReservationStatus.RESERVED, reservations[0].status());
            assertEquals("123 Main St",        reservations[0].locationAddress());
            assertEquals("2026-06-01",         reservations[0].date());
            assertEquals("10:00:00 - 11:30:00", reservations[0].timeSlot());
            assertEquals(2,                    reservations[0].guestsNumber());
            assertEquals(1,                    reservations[0].preOrder());
            assertEquals("waiter-1",           reservations[0].waiterId());
        }
    }

    @Test
    @DisplayName("Should return 200 with empty list when user has no reservations")
    void shouldReturn200WithEmptyListWhenNoReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(List.of(), List.of(), List.of(), List.of(), List.of());

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals(0, reservations.length);
        }
    }

    @Test
    @DisplayName("Should return 200 with multiple reservations")
    void shouldReturn200WithMultipleReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(
                            createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                                    ReservationStatus.RESERVED,    "2026-06-01T10:00:00", "2026-06-01T11:30:00", 2),
                            createReservationItem("res-002", TEST_EMAIL, "loc-2", "table-2", "waiter-2",
                                    ReservationStatus.FINISHED, "2026-05-15T14:00:00", "2026-05-15T15:30:00", 4)
                    ),
                    List.of(),
                    List.of(),
                    List.of(
                            createLocationItem("loc-1", "123 Main St"),
                            createLocationItem("loc-2", "456 Oak Ave")
                    ),
                    List.of(
                            createTableItem("table-1", 1),
                            createTableItem("table-2", 2)
                    )
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals(2, reservations.length);
        }
    }

    @Test
    @DisplayName("Should correctly count pre-orders for a reservation")
    void shouldCorrectlyCountPreOrders() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                            ReservationStatus.RESERVED, "2026-06-01T10:00:00", "2026-06-01T11:30:00", 3)),
                    List.of(
                            createOrderItem("order-001", "res-001"),
                            createOrderItem("order-002", "res-001"),
                            createOrderItem("order-003", "res-001")
                    ),
                    List.of(),
                    List.of(createLocationItem("loc-1", "123 Main St")),
                    List.of(createTableItem("table-1", 1))
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals(3, reservations[0].preOrder());
        }
    }

    @Test
    @DisplayName("Should correctly map feedbacks for a reservation")
    void shouldCorrectlyMapFeedbacks() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                            ReservationStatus.RESERVED, "2026-06-01T10:00:00", "2026-06-01T11:30:00", 2)),
                    List.of(),
                    List.of(createFeedbackItem("fb-001", "res-001", "loc-1", "Great!", 5,
                            "John", "Doe", false, true, "CUISINE_EXPERIENCE")),
                    List.of(createLocationItem("loc-1", "123 Main St")),
                    List.of(createTableItem("table-1", 1))
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals(1, reservations[0].feedbacks().size());
            assertEquals("fb-001", reservations[0].feedbacks().get(0).feedbackId());
            assertEquals("Great!", reservations[0].feedbacks().get(0).comment());
            assertEquals(5,        reservations[0].feedbacks().get(0).rating());
            assertEquals("John",   reservations[0].feedbacks().get(0).firstName());
            assertEquals("Doe",    reservations[0].feedbacks().get(0).lastName());
        }
    }

    @Test
    @DisplayName("Should return empty locationAddress when location is not found in DB")
    void shouldReturnEmptyAddressWhenLocationNotFound() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(createReservationItem("res-001", TEST_EMAIL, "loc-unknown", "table-1", "waiter-1",
                            ReservationStatus.RESERVED, "2026-06-01T10:00:00", "2026-06-01T11:30:00", 2)),
                    List.of(),
                    List.of(),
                    List.of(),  // empty Locations → address should fall back to ""
                    List.of(createTableItem("table-1", 1))
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals("", reservations[0].locationAddress());
        }
    }

    @Test
    @DisplayName("Should correctly parse and format timeSlot and date from startTime/endTime")
    void shouldCorrectlyFormatTimeSlot() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            stubScans(
                    List.of(createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                            ReservationStatus.RESERVED, "2026-06-01T09:30:00", "2026-06-01T11:00:00", 2)),
                    List.of(),
                    List.of(),
                    List.of(createLocationItem("loc-1", "123 Main St")),
                    List.of(createTableItem("table-1", 1))
            );

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
            assertEquals("2026-06-01",         reservations[0].date());
            assertEquals("09:30:00 - 11:00:00", reservations[0].timeSlot());
        }
    }

    // ─── TOKEN ERROR CASES ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 401 when Authorization header is missing")
    void shouldReturn400WhenTokenMissing() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any()))
                    .thenThrow(new com.restaurantbackendapp.exception.InvalidTokenException("Authorization header is required"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Expired or invalid token"));
        }
    }

    @Test
    @DisplayName("Should return 400 when token is invalid / malformed")
    void shouldReturn400WhenTokenInvalid() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn("bad.token");
            jwtUtil.when(() -> JWTUtil.extractEmail(eq("bad.token"), any()))
                    .thenThrow(new com.restaurantbackendapp.exception.InvalidTokenException("Invalid token"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken("bad.token"), context, new HashMap<>());

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Expired or invalid token"));
        }
    }

    @Test
    @DisplayName("Should return 400 when NullPointerException is thrown during token extraction")
    void shouldReturn400OnNullPointerException() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenThrow(new NullPointerException());

            APIGatewayProxyResponseEvent response =
                    handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing token"));
        }
    }

    // ─── DYNAMODB ERROR CASES ────────────────────────────────────────────────────

    @Test
    @DisplayName("Should return 400 when DynamoDB throws exception on scan")
    void shouldReturn400WhenDynamoDbThrowsException() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenThrow(new RuntimeException("DynamoDB connection failed"));

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Bad request"));
        }
    }

    @Test
    @DisplayName("Should log error when DynamoDB throws exception")
    void shouldLogErrorWhenDynamoDbFails() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(new RuntimeException("Timeout"));

            handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            verify(lambdaLogger).log(contains("ERROR"));
        }
    }

    // ─── RESPONSE VALIDATION ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(List.of()).build());

            APIGatewayProxyResponseEvent response =
                    handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*",               response.getHeaders().get("Access-Control-Allow-Origin"));
            assertEquals("*",               response.getHeaders().get("Access-Control-Allow-Methods"));
            assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
        }
    }

    @Test
    @DisplayName("Should scan all expected DynamoDB tables for a non-empty result")
    void shouldUseCorrectTableNames() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            // Track which tables were actually scanned
            Set<String> scannedTables = new HashSet<>();
            when(dynamoDB.scan(any(ScanRequest.class))).thenAnswer(inv -> {
                ScanRequest req = inv.getArgument(0);
                scannedTables.add(req.tableName());
                if (TBL_RESERVATIONS.equals(req.tableName())) {
                    return ScanResponse.builder().items(List.of(
                            createReservationItem("res-001", TEST_EMAIL, "loc-1", "table-1", "waiter-1",
                                    ReservationStatus.RESERVED, "2026-06-01T10:00:00", "2026-06-01T11:30:00", 2)
                    )).build();
                }
                if (TBL_LOCATIONS.equals(req.tableName())) {
                    return ScanResponse.builder().items(List.of(
                            createLocationItem("loc-1", "Main St")
                    )).build();
                }
                if (TBL_TABLES.equals(req.tableName())) {
                    return ScanResponse.builder().items(List.of(
                            createTableItem("table-1", 1)
                    )).build();
                }
                return ScanResponse.builder().items(List.of()).build();
            });

            handler.handle(buildRequestWithToken(TEST_TOKEN), context, new HashMap<>());

            assertTrue(scannedTables.contains(TBL_RESERVATIONS), "Reservations table must be scanned");
            assertTrue(scannedTables.contains(TBL_ORDERS),       "Orders table must be scanned");
            assertTrue(scannedTables.contains(TBL_FEEDBACK),     "Feedback table must be scanned");
            assertTrue(scannedTables.contains(TBL_LOCATIONS),    "Locations table must be scanned");
            assertTrue(scannedTables.contains(TBL_TABLES),       "Tables table must be scanned");
        }
    }

    // ─── HANDLER INTERFACE ───────────────────────────────────────────────────────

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
}
*/
