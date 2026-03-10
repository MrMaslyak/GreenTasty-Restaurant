package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetReservationHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.*;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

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
            handler = new GetReservationHandler(objectMapper, dynamoDB, tablePrefix);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            // Insert a shared location used by all tests
            insertLocation(TEST_LOCATION_ID, "100 Integration Test Blvd");
            insertTable(TEST_TABLE_ID, 1);

            System.out.println("setUp completed. TABLE_PREFIX=" + tablePrefix);
        } catch (Exception e) {
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @AfterAll
    static void tearDown() {
        try {
            deleteLocation(TEST_LOCATION_ID);
            deleteTable(TEST_TABLE_ID);
        } catch (Exception ignored) {}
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

            insertReservation(reservationId1, TEST_EMAIL, TEST_LOCATION_ID, TEST_TABLE_ID, TEST_WAITER_ID,
                    "Active", "2026-08-01T10:00:00", "2026-08-01T11:30:00", 2);
            insertReservation(reservationId2, TEST_EMAIL, TEST_LOCATION_ID, TEST_TABLE_ID, TEST_WAITER_ID,
                    "Completed", "2026-07-15T14:00:00", "2026-07-15T15:30:00", 4);

            // Orders for reservationId1
            orderId1 = "inttest-order-" + UUID.randomUUID().toString().substring(0, 8);
            orderId2 = "inttest-order-" + UUID.randomUUID().toString().substring(0, 8);
            insertOrder(orderId1, reservationId1);
            insertOrder(orderId2, reservationId1);

            // Feedback for reservationId1
            feedbackId1 = "inttest-fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId1, reservationId1, TEST_LOCATION_ID,
                    "Wonderful experience", 5, "Anna", "Smith", false, true, "CUISINE_EXPERIENCE");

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

    // ===== HAPPY PATH =====

    @Test
    @Order(1)
    @DisplayName("Should return 200 with all reservations for the authenticated user")
    void shouldReturnAllReservationsForUser() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

        assertEquals(2, reservations.length, "Should return exactly 2 reservations for test user");
        System.out.println("Test passed: found " + reservations.length + " reservations");
    }

    @Test
    @Order(2)
    @DisplayName("Should return correct location address for each reservation")
    void shouldReturnCorrectLocationAddress() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

        for (ReservationDetailResponse res : reservations) {
            assertEquals("100 Integration Test Blvd", res.locationAddress());
        }
        System.out.println("Test passed: location addresses are correct");
    }

    @Test
    @Order(3)
    @DisplayName("Should correctly count pre-orders per reservation")
    void shouldCorrectlyCountPreOrders() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

        Optional<ReservationDetailResponse> res1 = Arrays.stream(reservations)
                .filter(r -> reservationId1.equals(r.reservationId()))
                .findFirst();

        assertTrue(res1.isPresent());
        assertEquals(2, res1.get().preOrder(), "Should have 2 pre-orders for reservation 1");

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
    void shouldCorrectlyMapFeedbacks() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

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
    void shouldCorrectlyFormatDateAndTimeSlot() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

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
    void shouldReturnEmptyListWhenNoReservations() throws Exception {
        APIGatewayProxyRequestEvent request = buildRequestWithJwt("no-reservations@example.com");
        
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);
        assertEquals(0, reservations.length);

        System.out.println("Test passed: empty list returned for user with no reservations");
    }

    @Test
    @Order(7)
    @DisplayName("Should not return reservations belonging to another user")
    void shouldNotReturnOtherUsersReservations() throws Exception {
        String otherResId = "inttest-res-other-" + UUID.randomUUID().toString().substring(0, 8);
        insertReservation(otherResId, OTHER_EMAIL, TEST_LOCATION_ID, TEST_TABLE_ID, TEST_WAITER_ID,
                "Active", "2026-08-10T12:00:00", "2026-08-10T13:30:00", 1);

        try {
            APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);
            
            APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

            assertEquals(200, response.getStatusCode());
            ReservationDetailResponse[] reservations = objectMapper.readValue(
                    response.getBody(), ReservationDetailResponse[].class);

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
    void shouldReturnEmptyFeedbacksListWhenNone() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);
        
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());
        
        assertEquals(200, response.getStatusCode());
        ReservationDetailResponse[] reservations = objectMapper.readValue(
                response.getBody(), ReservationDetailResponse[].class);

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
    void shouldIncludeCorsHeaders() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));

        System.out.println("Test passed: CORS headers present");
    }

    @Test
    @Order(12)
    @DisplayName("Should return response body as a valid JSON array")
    void shouldReturnValidJsonArray() throws Exception {
        
        APIGatewayProxyRequestEvent request = buildRequestWithJwt(TEST_EMAIL);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().startsWith("["), "Body should be a JSON array");
        assertTrue(response.getBody().endsWith("]"), "Body should be a JSON array");
        assertDoesNotThrow(() ->
                objectMapper.readValue(response.getBody(), ReservationDetailResponse[].class));

        System.out.println("Test passed: response is valid JSON array");
    }

    // ===== HELPER METHODS =====

    /**
     * Builds a request with a real JWT containing the given email.
     * Adjust token generation to match your JWTUtil implementation.
     */
    private APIGatewayProxyRequestEvent buildRequestWithJwt(String email) {
        String token = generateTestJwt(email);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + token));
        return request;
    }

    /**
     * Generate a test JWT. Replace with your project's actual JWT signing logic.
     */
    private String generateTestJwt(String email) {
        // Base64-encoded payload: {"email":"<email>"}
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\"}").getBytes());
        return header + "." + payload + ".signature";
    }

    // ===== DynamoDB helpers =====

    private static void insertLocation(String locationId, String address) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("locationId", AttributeValue.builder().s(locationId).build());
        item.put("address", AttributeValue.builder().s(address).build());
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Locations")
                .item(item)
                .build());
    }

    private static void deleteLocation(String locationId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Locations")
                .key(Map.of("locationId", AttributeValue.builder().s(locationId).build()))
                .build());
    }

    private void insertReservation(String reservationId, String customerId, String locationId,
                                   String tableId, String waiterId, String status, String startTime,
                                   String endTime, int guestsCount) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", AttributeValue.builder().s(reservationId).build());
        item.put("customerId", AttributeValue.builder().s(customerId).build());
        item.put("locationId", AttributeValue.builder().s(locationId).build());
        item.put("tableId", AttributeValue.builder().s(tableId).build());
        item.put("waiterId", AttributeValue.builder().s(waiterId).build());
        item.put("status", AttributeValue.builder().s(status).build());
        item.put("startTime", AttributeValue.builder().s(startTime).build());
        item.put("endTime", AttributeValue.builder().s(endTime).build());
        item.put("guestsCount", AttributeValue.builder().n(String.valueOf(guestsCount)).build());
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Reservations")
                .item(item)
                .build());
    }

    private void deleteReservation(String reservationId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Reservations")
                .key(Map.of("reservationId", AttributeValue.builder().s(reservationId).build()))
                .build());
    }

    private void insertOrder(String orderId, String reservationId) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("orderId", AttributeValue.builder().s(orderId).build());
        item.put("reservationId", AttributeValue.builder().s(reservationId).build());
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Orders")
                .item(item)
                .build());
    }

    private void deleteOrder(String orderId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Orders")
                .key(Map.of("orderId", AttributeValue.builder().s(orderId).build()))
                .build());
    }

    private void insertFeedback(String feedbackId, String reservationId, String locationId,
                                String comment, int rating, String firstName, String lastName,
                                boolean isAnonymous, boolean isModerated, String type) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s(feedbackId).build());
        item.put("reservationId", AttributeValue.builder().s(reservationId).build());
        item.put("locationId", AttributeValue.builder().s(locationId).build());
        item.put("comment", AttributeValue.builder().s(comment).build());
        item.put("rating", AttributeValue.builder().n(String.valueOf(rating)).build());
        item.put("firstName", AttributeValue.builder().s(firstName).build());
        item.put("lastName", AttributeValue.builder().s(lastName).build());
        item.put("isAnonymous", AttributeValue.builder().bool(isAnonymous).build());
        item.put("isModerated", AttributeValue.builder().bool(isModerated).build());
        item.put("type", AttributeValue.builder().s(type).build());
        item.put("createdAt", AttributeValue.builder().s(System.currentTimeMillis() + "").build());
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Feedback")
                .item(item)
                .build());
    }

    private void deleteFeedback(String feedbackId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Feedback")
                .key(Map.of("feedbackId", AttributeValue.builder().s(feedbackId).build()))
                .build());
    }

    private static void insertTable(String tableId, int tableNumber) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("tableId", AttributeValue.builder().s(tableId).build());
        item.put("tableNumber", AttributeValue.builder().n(String.valueOf(tableNumber)).build());
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-Tables")
                .item(item)
                .build());
    }

    private static void deleteTable(String tableId) {
        dynamoDB.deleteItem(DeleteItemRequest.builder()
                .tableName(tablePrefix + "-Tables")
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .build());
    }

    private void deleteAllTestData() {
        if (reservationId1 != null) deleteReservation(reservationId1);
        if (reservationId2 != null) deleteReservation(reservationId2);
        if (orderId1 != null) deleteOrder(orderId1);
        if (orderId2 != null) deleteOrder(orderId2);
        if (feedbackId1 != null) deleteFeedback(feedbackId1);
    }
}
