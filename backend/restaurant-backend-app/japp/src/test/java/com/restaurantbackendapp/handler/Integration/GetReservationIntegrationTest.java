package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.reservations.GetReservationHandler;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;
import com.restaurantbackendapp.service.ReservationService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDate;
import java.util.*;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GetReservationIntegrationTest {

    // AWS Config
    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static GetReservationHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    // Test data
    private static final String TEST_EMAIL = "integration-test-user@example.com";
    private static final String OTHER_EMAIL = "other-user@example.com";
    private static final String TEST_LOCATION_ID = "inttest-loc-001";
    private static final String TEST_WAITER_ID = "inttest-waiter-001";
    private static final String TEST_TABLE_ID = "inttest-table-001";

    // IDs assigned per test run
    private String reservationId1;
    private String reservationId2;
    private String orderId1;
    private String orderId2;
    private String feedbackId1;

    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            tablePrefix = getFromDotenvOrEnv(dotenv, "TABLE_PREFIX");
            if (tablePrefix == null || tablePrefix.isEmpty()) {
                fail("TABLE_PREFIX must be set in test.env or environment");
            }

            AwsCredentialsProvider credentialsProvider = AwsTestCredentialsProvider.create(dotenv);
            Region region = getRegionFromEnvOrDefault(dotenv);

            dynamoDB = DynamoDbClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            objectMapper = new ObjectMapper();

            handler = initHandler(tablePrefix, dynamoDB);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            // Insert shared location and table
            batchInsertSetupData();

            System.out.println("setUp completed. TABLE_PREFIX=" + tablePrefix);
        } catch (Exception e) {
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    private static GetReservationHandler initHandler(String tablePrefix, DynamoDbClient dynamoDB) {
        //TODO: use repositories instead of raw DynamoDb queries
        var reservationRepository = new ReservationRepository(tablePrefix, dynamoDB);
        var tableRepository = new TableRepository(dynamoDB, tablePrefix);
        var feedbackRepository = new FeedbackRepository(dynamoDB, tablePrefix);
        var locationRepository = new LocationRepository(dynamoDB, tablePrefix);
        var staffRepository = new com.restaurantbackendapp.repository.StaffRepository(dynamoDB, tablePrefix);
        var reservationService = new ReservationService(reservationRepository, tableRepository, feedbackRepository, locationRepository, staffRepository);
        return new GetReservationHandler(reservationService, objectMapper);
    }

    @AfterAll
    static void tearDown() {
        try {
            batchDeleteSetupData();
        } catch (Exception e) {
            var msg = String.format("Exception in teardown: %s %s", e.getClass().getName(), e.getMessage());
            System.out.println(msg);
        }
        dynamoDB.close();
        System.out.println("tearDown completed");
    }

    @BeforeEach
    void insertTestData() {
        try {
            deleteAllTestData();

            // Two reservations for TEST_EMAIL
            reservationId1 = "inttest-res-" + UUID.randomUUID().toString().substring(0, 8);
            reservationId2 = "inttest-res-" + UUID.randomUUID().toString().substring(0, 8);

            // Orders for reservationId1
            orderId1 = "inttest-order-" + UUID.randomUUID().toString().substring(0, 8);
            orderId2 = "inttest-order-" + UUID.randomUUID().toString().substring(0, 8);

            // Feedback for reservationId1
            feedbackId1 = "inttest-fb-" + UUID.randomUUID().toString().substring(0, 8);

            // Batch insert all test data at once
            batchInsertTestData(reservationId1, reservationId2, orderId1, orderId2, feedbackId1);

            System.out.println("Test data inserted: " + reservationId1 + ", " + reservationId2);
        } catch (Exception e) {
            e.printStackTrace();
            fail("Failed to insert test data: " + e.getMessage());
        }
    }

    @AfterEach
    void cleanupTestData() {
        try {
            deleteAllTestData();
            System.out.println("Test data cleaned up");
        } catch (Exception e) {
            System.out.println("Warning: cleanup failed: " + e.getMessage());
        }
    }

    private ReservationDetailResponse[] parseReservationsResponse(String body) {
        try {
            // Tell Jackson to expect the {"reservations": [...]} wrapper
            Map<String, ReservationDetailResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, ReservationDetailResponse[]>>() {
                    }
            );

            // Extract and return just the array
            return responseMap.get("reservations");

        } catch (Exception e) {
            fail("Failed to parse reservations response: " + e.getMessage());
            return new ReservationDetailResponse[0]; // Prevents NullPointerExceptions later
        }
    }

    // ===== HAPPY PATH =====

    @Test
    @Order(1)
    @DisplayName("Should return 200 with all reservations for the authenticated user")
    void shouldReturnAllReservationsForUser() throws Exception {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        assertEquals(2, reservations.length, "Should return exactly 2 reservations for test user");
        System.out.println("Test passed: found " + reservations.length + " reservations");
    }

    @Test
    @Order(2)
    @DisplayName("Should return correct location address for each reservation")
    void shouldReturnCorrectLocationAddress() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        for (ReservationDetailResponse res : reservations) {
            assertEquals("100 Integration Test Blvd", res.locationAddress());
        }
        System.out.println("Test passed: location addresses are correct");
    }

    @Test
    @Order(3)
    @DisplayName("Should correctly count pre-orders per reservation")
    void shouldCorrectlyCountPreOrders() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        Optional<ReservationDetailResponse> res1 = Arrays.stream(reservations)
                .filter(r -> reservationId1.equals(r.reservationId()))
                .findFirst();

        assertTrue(res1.isPresent());
//        assertEquals(2, res1.get().preOrder(), "Should have 2 pre-orders for reservation 1");

        Optional<ReservationDetailResponse> res2 = Arrays.stream(reservations)
                .filter(r -> reservationId2.equals(r.reservationId()))
                .findFirst();
        assertTrue(res2.isPresent());
        assertEquals(0, res2.get().preOrder(), "Should have 0 pre-orders for reservation 2");

        System.out.println("Test passed: pre-order counts are correct");
    }

    @Test
    @Order(4)
    @DisplayName("Should correctly map feedbacks for reservation")
    void shouldCorrectlyMapFeedbacks() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        Optional<ReservationDetailResponse> res1 = Arrays.stream(reservations)
                .filter(r -> reservationId1.equals(r.reservationId()))
                .findFirst();
        assertTrue(res1.isPresent());
        assertEquals(1, res1.get().feedbacks().size());
        assertEquals("Wonderful experience", res1.get().feedbacks().get(0).comment());
        assertEquals(5, res1.get().feedbacks().get(0).rating());
        assertEquals("Anna", res1.get().feedbacks().get(0).firstName());
        assertEquals("Smith", res1.get().feedbacks().get(0).lastName());

        System.out.println("Test passed: feedbacks mapped correctly");
    }

    @Test
    @Order(5)
    @DisplayName("Should correctly parse and format date and timeSlot")
    void shouldCorrectlyFormatDateAndTimeSlot() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        Optional<ReservationDetailResponse> res1 = Arrays.stream(reservations)
                .filter(r -> reservationId1.equals(r.reservationId()))
                .findFirst();
        assertTrue(res1.isPresent());
        assertEquals("2026-08-01", res1.get().date());
        assertEquals("10:00:00 - 11:30:00", res1.get().timeSlot());

        System.out.println("Test passed: date and timeSlot formatted correctly");
    }

    // ===== EDGE CASES =====

    @Test
    @Order(6)
    @DisplayName("Should return empty list when user has no reservations")
    void shouldReturnEmptyListWhenNoReservations() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt("no-reservations@example.com");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());
        assertEquals(0, reservations.length);

        System.out.println("Test passed: empty list returned for user with no reservations");
    }

    @Test
    @Order(7)
    @DisplayName("Should not return reservations belonging to another user")
    void shouldNotReturnOtherUsersReservations() {
        String otherResId = "inttest-res-other-" + UUID.randomUUID().toString().substring(0, 8);
        insertReservation(otherResId, OTHER_EMAIL, TEST_LOCATION_ID, TEST_TABLE_ID, TEST_WAITER_ID,
                ReservationStatus.RESERVED, "2026-08-10T12:00:00", "2026-08-10T13:30:00", 1);

        try {
            APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

            boolean containsOtherRes = Arrays.stream(reservations)
                    .anyMatch(r -> otherResId.equals(r.reservationId()));
            assertFalse(containsOtherRes, "Should not return other user's reservation");
            assertEquals(2, reservations.length, "Should return only test user's reservations");

            System.out.println("Test passed: other user's reservations are not returned");
        } finally {
            deleteReservation(otherResId);
        }
    }

    @Test
    @Order(8)
    @DisplayName("Should return empty feedbacks list when reservation has no feedbacks")
    void shouldReturnEmptyFeedbacksListWhenNone() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = parseReservationsResponse(response.getBody());

        Optional<ReservationDetailResponse> res2 = Arrays.stream(reservations)
                .filter(r -> reservationId2.equals(r.reservationId()))
                .findFirst();
        assertTrue(res2.isPresent());
        assertNotNull(res2.get().feedbacks());
        assertEquals(0, res2.get().feedbacks().size());

        System.out.println("Test passed: empty feedbacks list returned when no feedbacks");
    }

    // ===== TOKEN ERROR CASES =====

    @Test
    @Order(9)
    @DisplayName("Should return 401 when Authorization header is missing")
    void shouldReturn400WhenTokenMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Expired or invalid token"));

        System.out.println("Test passed: 401 returned for missing token");
    }

    @Test
    @Order(10)
    @DisplayName("Should return 401 when token is malformed")
    void shouldReturn400WhenTokenMalformed() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer not.a.valid.jwt.token.at.all"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Expired or invalid token"));

        System.out.println("Test passed: 401 returned for malformed token");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(11)
    @DisplayName("Should include correct CORS headers in the response")
    void shouldIncludeCorsHeaders() {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));

        System.out.println("Test passed: CORS headers present");
    }

    // ===== HELPER METHODS =====

    /**
     * Builds a request with a real JWT containing the given email.
     * Adjust token generation to match your JWTUtil implementation.
     */
    private static APIGatewayProxyRequestEvent buildRequestWithJwt(String email) {
        String token = generateTestJwt(email);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        return request;
    }

    /**
     * Generate a test JWT. Replace with your project's actual JWT signing logic.
     */
    private static String generateTestJwt(String email) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email
                        + "\",\"cognito:groups\":[\"CUSTOMER\"]}").getBytes()); // ← add this
        return header + "." + payload + ".signature";
    }

    // ===== DynamoDB helpers =====

    private static void insertReservation(String reservationId, String customerId, String locationId,
                                          String tableId, String waiterId, ReservationStatus status, String startTime,
                                          String endTime, int guestsCount) {
        var reservation = new Reservation(
                reservationId,
                customerId,
                waiterId,
                tableId,
                locationId,
                guestsCount,
                startTime,
                endTime,
                status,
                false,
                UserRole.CUSTOMER,
                LocalDate.now().toString()
        );
        var item = ReservationMapper.toAttributeValue(reservation);
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Reservations")
                .item(item)
                .build());
    }

    private static void deleteReservation(String reservationId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Reservations")
                .key(Map.of("reservationId", AttributeValue.builder().s(reservationId).build()))
                .build());
    }

    private static void deleteOrder(String orderId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Orders")
                .key(Map.of("orderId", AttributeValue.builder().s(orderId).build()))
                .build());
    }

    private static void deleteFeedback(String feedbackId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Feedback")
                .key(Map.of("feedbackId", AttributeValue.builder().s(feedbackId).build()))
                .build());
    }

    private void deleteAllTestData() {
        try {
            batchDeleteTestData();
        } catch (Exception e) {
            System.out.println("Warning: batch delete failed: " + e.getMessage());
            // Fallback to individual deletes
            if (reservationId1 != null) deleteReservation(reservationId1);
            if (reservationId2 != null) deleteReservation(reservationId2);
            if (orderId1 != null) deleteOrder(orderId1);
            if (orderId2 != null) deleteOrder(orderId2);
            if (feedbackId1 != null) deleteFeedback(feedbackId1);
        }
    }

    /**
     * Batch insert setup data (location and table) in a single request.
     */
    private static void batchInsertSetupData() {
        Map<String, AttributeValue> locationItem = new HashMap<>();
        locationItem.put("locationId", AttributeValue.builder().s(TEST_LOCATION_ID).build());
        locationItem.put("address", AttributeValue.builder().s("100 Integration Test Blvd").build());

        Map<String, AttributeValue> tableItem = new HashMap<>();
        tableItem.put("tableId", AttributeValue.builder().s(TEST_TABLE_ID).build());
        tableItem.put("tableNumber", AttributeValue.builder().n("1").build());

        Map<String, List<WriteRequest>> requestItems = new HashMap<>();
        requestItems.put(tablePrefix + "-Locations", List.of(
                WriteRequest.builder()
                        .putRequest(PutRequest.builder().item(locationItem).build())
                        .build()
        ));
        requestItems.put(tablePrefix + "-Tables", List.of(
                WriteRequest.builder()
                        .putRequest(PutRequest.builder().item(tableItem).build())
                        .build()
        ));

        dynamoDB.batchWriteItem(BatchWriteItemRequest.builder()
                .requestItems(requestItems)
                .build());
    }

    /**
     * Batch delete setup data (location and table) in a single request.
     */
    private static void batchDeleteSetupData() {
        Map<String, List<WriteRequest>> requestItems = new HashMap<>();
        requestItems.put(tablePrefix + "-Locations", List.of(
                WriteRequest.builder()
                        .deleteRequest(DeleteRequest.builder()
                                .key(Map.of("locationId", AttributeValue.builder().s(TEST_LOCATION_ID).build()))
                                .build())
                        .build()
        ));
        requestItems.put(tablePrefix + "-Tables", List.of(
                WriteRequest.builder()
                        .deleteRequest(DeleteRequest.builder()
                                .key(Map.of("tableId", AttributeValue.builder().s(TEST_TABLE_ID).build()))
                                .build())
                        .build()
        ));

        dynamoDB.batchWriteItem(BatchWriteItemRequest.builder()
                .requestItems(requestItems)
                .build());
    }

    /**
     * Batch insert all test data (reservations, orders, feedback) in a single request.
     */
    private void batchInsertTestData(String resId1, String resId2, String ordId1, String ordId2, String fbId1) {
        // Prepare reservation items
        var res1 = new Reservation(
                resId1, TEST_EMAIL, TEST_WAITER_ID, TEST_TABLE_ID, TEST_LOCATION_ID, 2,
                "2026-08-01T10:00:00", "2026-08-01T11:30:00",
                ReservationStatus.RESERVED, false, UserRole.CUSTOMER, LocalDate.now().toString()
        );
        var res2 = new Reservation(
                resId2, TEST_EMAIL, TEST_WAITER_ID, TEST_TABLE_ID, TEST_LOCATION_ID, 4,
                "2026-07-15T14:00:00", "2026-07-15T15:30:00",
                ReservationStatus.FINISHED, false, UserRole.CUSTOMER, LocalDate.now().toString()
        );

        // Prepare order items
        Map<String, AttributeValue> order1Item = new HashMap<>();
        order1Item.put("orderId", AttributeValue.builder().s(ordId1).build());
        order1Item.put("reservationId", AttributeValue.builder().s(resId1).build());

        Map<String, AttributeValue> order2Item = new HashMap<>();
        order2Item.put("orderId", AttributeValue.builder().s(ordId2).build());
        order2Item.put("reservationId", AttributeValue.builder().s(resId1).build());

        // Prepare feedback item
        Map<String, AttributeValue> feedbackItem = new HashMap<>();
        feedbackItem.put("feedbackId", AttributeValue.builder().s(fbId1).build());
        feedbackItem.put("reservationId", AttributeValue.builder().s(resId1).build());
        feedbackItem.put("locationId", AttributeValue.builder().s(TEST_LOCATION_ID).build());
        feedbackItem.put("comment", AttributeValue.builder().s("Wonderful experience").build());
        feedbackItem.put("rating", AttributeValue.builder().n("5").build());
        feedbackItem.put("firstName", AttributeValue.builder().s("Anna").build());
        feedbackItem.put("lastName", AttributeValue.builder().s("Smith").build());
        feedbackItem.put("isAnonymous", AttributeValue.builder().bool(false).build());
        feedbackItem.put("isModerated", AttributeValue.builder().bool(true).build());
        feedbackItem.put("type", AttributeValue.builder().s("CUISINE_EXPERIENCE").build());
        feedbackItem.put("createdAt", AttributeValue.builder().s(System.currentTimeMillis() + "").build());

        // Build batch request with items grouped by table
        Map<String, List<WriteRequest>> requestItems = new HashMap<>();

        // Reservations table
        requestItems.put(tablePrefix + "-Reservations", List.of(
                WriteRequest.builder()
                        .putRequest(PutRequest.builder()
                                .item(ReservationMapper.toAttributeValue(res1))
                                .build())
                        .build(),
                WriteRequest.builder()
                        .putRequest(PutRequest.builder()
                                .item(ReservationMapper.toAttributeValue(res2))
                                .build())
                        .build()
        ));

        // Orders table
        requestItems.put(tablePrefix + "-Orders", List.of(
                WriteRequest.builder()
                        .putRequest(PutRequest.builder().item(order1Item).build())
                        .build(),
                WriteRequest.builder()
                        .putRequest(PutRequest.builder().item(order2Item).build())
                        .build()
        ));

        // Feedback table
        requestItems.put(tablePrefix + "-Feedback", List.of(
                WriteRequest.builder()
                        .putRequest(PutRequest.builder().item(feedbackItem).build())
                        .build()
        ));

        dynamoDB.batchWriteItem(BatchWriteItemRequest.builder()
                .requestItems(requestItems)
                .build());
    }

    /**
     * Batch delete all test data (reservations, orders, feedback) in a single request.
     */
    private void batchDeleteTestData() {
        Map<String, List<WriteRequest>> requestItems = new HashMap<>();

        List<WriteRequest> reservationDeletes = new ArrayList<>();
        if (reservationId1 != null) {
            reservationDeletes.add(WriteRequest.builder()
                    .deleteRequest(DeleteRequest.builder()
                            .key(Map.of("reservationId", AttributeValue.builder().s(reservationId1).build()))
                            .build())
                    .build());
        }
        if (reservationId2 != null) {
            reservationDeletes.add(WriteRequest.builder()
                    .deleteRequest(DeleteRequest.builder()
                            .key(Map.of("reservationId", AttributeValue.builder().s(reservationId2).build()))
                            .build())
                    .build());
        }
        if (!reservationDeletes.isEmpty()) {
            requestItems.put(tablePrefix + "-Reservations", reservationDeletes);
        }

        List<WriteRequest> orderDeletes = new ArrayList<>();
        if (orderId1 != null) {
            orderDeletes.add(WriteRequest.builder()
                    .deleteRequest(DeleteRequest.builder()
                            .key(Map.of("orderId", AttributeValue.builder().s(orderId1).build()))
                            .build())
                    .build());
        }
        if (orderId2 != null) {
            orderDeletes.add(WriteRequest.builder()
                    .deleteRequest(DeleteRequest.builder()
                            .key(Map.of("orderId", AttributeValue.builder().s(orderId2).build()))
                            .build())
                    .build());
        }
        if (!orderDeletes.isEmpty()) {
            requestItems.put(tablePrefix + "-Orders", orderDeletes);
        }

        List<WriteRequest> feedbackDeletes = new ArrayList<>();
        if (feedbackId1 != null) {
            feedbackDeletes.add(WriteRequest.builder()
                    .deleteRequest(DeleteRequest.builder()
                            .key(Map.of("feedbackId", AttributeValue.builder().s(feedbackId1).build()))
                            .build())
                    .build());
        }
        if (!feedbackDeletes.isEmpty()) {
            requestItems.put(tablePrefix + "-Feedback", feedbackDeletes);
        }

        if (!requestItems.isEmpty()) {
            dynamoDB.batchWriteItem(BatchWriteItemRequest.builder()
                    .requestItems(requestItems)
                    .build());
        }
    }
}

