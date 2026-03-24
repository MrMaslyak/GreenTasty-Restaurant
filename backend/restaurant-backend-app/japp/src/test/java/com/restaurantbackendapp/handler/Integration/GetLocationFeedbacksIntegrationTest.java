package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.locations.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.service.FeedbackService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("GetLocationFeedbacks Integration Tests")
class GetLocationFeedbacksIntegrationTest {

    // AWS Config
    private static String tablePrefix;

    private static DynamoDbClient dynamoDB;
    private static GetLocationFeedbacksHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    private static final String TEST_LOCATION_ID = "loc-001";
    private static final String TEST_LOCATION_ID_2 = "loc-002";

    // Test data IDs
    private String feedbackId1;
    private String feedbackId2;
    private String feedbackId3;
    private String feedbackId4;
    private String feedbackId5;
    private String feedbackId6;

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

            FeedbackRepository feedbackRepository = new FeedbackRepository(dynamoDB, tablePrefix);
            ReservationRepository reservationRepository = new ReservationRepository(tablePrefix, dynamoDB);
            LocationRepository locationRepository = new LocationRepository(dynamoDB, tablePrefix);
            UserRepository userRepository = new UserRepository(dynamoDB, tablePrefix);
            FeedbackService feedbackService = new FeedbackService(feedbackRepository, reservationRepository, locationRepository, userRepository);
            handler = new GetLocationFeedbacksHandler(objectMapper, feedbackService);

            // Mock Lambda Context and Logger
            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("setUp completed successfully");
            System.out.println("Using TABLE_PREFIX: " + tablePrefix);

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @AfterAll
    static void tearDown() {
        if (dynamoDB != null) {
            dynamoDB.close();
        }
        System.out.println("tearDown completed");
    }

    @BeforeEach
    void insertTestData() {
        try {
            // Очищення перед початком
            deleteAllTestFeedbacks();

            // Insert CUISINE_EXPERIENCE feedbacks
            feedbackId1 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId1, TEST_LOCATION_ID, 5, "Excellent cuisine!", "CUISINE_EXPERIENCE",
                    "John Doe", "https://example.com/avatar1.jpg", false);

            feedbackId2 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId2, TEST_LOCATION_ID, 4, "Good quality food", "CUISINE_EXPERIENCE",
                    "Jane Smith", "https://example.com/avatar2.jpg", false);

            feedbackId3 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId3, TEST_LOCATION_ID, 3, "Average taste", "CUISINE_EXPERIENCE",
                    "Anonymous", "", true);

            // Insert SERVICE_QUALITY feedbacks
            feedbackId4 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId4, TEST_LOCATION_ID, 5, "Fast service", "SERVICE_QUALITY",
                    "Bob Johnson", "https://example.com/avatar3.jpg", false);

            feedbackId5 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId5, TEST_LOCATION_ID, 4, "Polite staff", "SERVICE_QUALITY",
                    "Alice Brown", "https://example.com/avatar4.jpg", false);

            // Insert feedback for second location
            feedbackId6 = "fb-" + UUID.randomUUID().toString().substring(0, 8);
            insertFeedback(feedbackId6, TEST_LOCATION_ID_2, 5, "Best place ever", "CUISINE_EXPERIENCE",
                    "Charlie Wilson", "https://example.com/avatar5.jpg", false);

            System.out.println("Test data inserted successfully");
        } catch (Exception e) {
            System.out.println("Failed to insert test data: " + e.getMessage());
            e.printStackTrace();
            fail("Failed to insert test data: " + e.getMessage());
        }
    }

    @AfterEach
    void cleanupTestData() {
        try {
            deleteAllTestFeedbacks();
            System.out.println("Test data cleaned up successfully");
        } catch (Exception e) {
            System.out.println("Failed to cleanup test data: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ===== HAPPY PATH: FILTERING BY TYPE =====

    @Test
    @Order(1)
    @DisplayName("Should return feedbacks for location with type=CUISINE_EXPERIENCE")
    void shouldReturnCuisineExperienceFeedbacks() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(3, responseBody.numberOfElements());
        responseBody.content().forEach(feedback -> assertNotNull(feedback.id()));
    }

    @Test
    @Order(2)
    @DisplayName("Should return feedbacks for location with type=SERVICE_QUALITY")
    void shouldReturnServiceQualityFeedbacks() {
        APIGatewayProxyRequestEvent request = buildRequest("SERVICE_QUALITY", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(2, responseBody.numberOfElements());
    }

    // ===== FILTERING BY LOCATION ID =====

    @Test
    @Order(3)
    @DisplayName("Should correctly filter feedbacks by locationId")
    void shouldFilterByLocationId() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID_2));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(1, responseBody.numberOfElements());
        assertEquals(feedbackId6, responseBody.content().get(0).id());
    }

    // ===== PAGINATION TESTS =====

    @Test
    @Order(4)
    @DisplayName("Should correctly apply pagination with page and size parameters")
    void shouldApplyPagination() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 1, 2);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(1, responseBody.numberOfElements()); // Last page has only 1 item
        assertEquals(2, responseBody.totalPages()); // 3 items / 2 per page = 2 pages
        assertTrue(responseBody.last());
    }

    @Test
    @Order(5)
    @DisplayName("Should return empty result when page is beyond available data")
    void shouldReturnEmptyResultForOutOfRangePage() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 10, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(0, responseBody.numberOfElements());
        assertEquals(1, responseBody.totalPages()); // Total pages is still calculated based on total items
    }

    // ===== SORTING TESTS =====

    @Test
    @Order(6)
    @DisplayName("Should correctly apply sorting by rating descending")
    void shouldSortByRatingDescending() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        request.setMultiValueQueryStringParameters(Map.of("sort", List.of("rate,desc")));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(3, responseBody.numberOfElements());
        assertEquals(5, responseBody.content().get(0).rate());
        assertEquals(4, responseBody.content().get(1).rate());
        assertEquals(3, responseBody.content().get(2).rate());
    }

    @Test
    @Order(7)
    @DisplayName("Should support multi-level sorting and map sort metadata correctly")
    void shouldSupportMultiLevelSorting() {
        APIGatewayProxyRequestEvent request = buildRequest("SERVICE_QUALITY", 0, 20);
        request.setMultiValueQueryStringParameters(Map.of("sort", List.of("rate,desc", "date,asc")));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(2, responseBody.numberOfElements());
        assertEquals(2, responseBody.sort().size());

        // Перевіряємо, чи повернулися правильні метадані сортування
        assertEquals("DESC", responseBody.sort().get(0).direction());
        assertEquals("rate", responseBody.sort().get(0).property());
        assertEquals("ASC", responseBody.sort().get(1).direction());
        assertEquals("date", responseBody.sort().get(1).property());
    }

    // ===== EDGE CASES =====

    @Test
    @Order(8)
    @DisplayName("Should return empty result when no feedbacks exist for location")
    void shouldReturnEmptyResultWhenNoFeedbacksExist() {
        String nonExistentLocation = "loc-nonexistent";
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", nonExistentLocation));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(0, responseBody.numberOfElements());
        assertEquals(0, responseBody.totalPages());
    }

    // ===== ERROR CASES =====

    @Test
    @Order(9)
    @DisplayName("Should return HTTP 400 when type query parameter is missing")
    void shouldReturn400WhenTypeMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        // Встановлюємо лише пагінацію, без "type"
        request.setQueryStringParameters(Map.of("page", "0", "size", "20"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(400, response.getStatusCode());
        // Сервіс тепер генерує власне повідомлення
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    @Test
    @Order(10)
    @DisplayName("Should return HTTP 400 when type query parameter is invalid")
    void shouldReturn400WhenTypeInvalid() {
        APIGatewayProxyRequestEvent request = buildRequest("INVALID_TYPE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(11)
    @DisplayName("Should include correct CORS headers in the response")
    void shouldIncludeCorsHeaders() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    @Order(12)
    @DisplayName("Should correctly map all feedback attributes")
    void shouldCorrectlyMapFeedbackAttributes() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertTrue(responseBody.numberOfElements() > 0);

        var feedback = responseBody.content().get(0);
        assertNotNull(feedback.id());
        assertTrue(feedback.rate() > 0);
        assertNotNull(feedback.comment());
        assertNotNull(feedback.userName());
        assertNotNull(feedback.userAvatarUrl());
        assertNotNull(feedback.date());
    }

    @Test
    @Order(13)
    @DisplayName("Should handle anonymous feedbacks correctly")
    void shouldHandleAnonymousFeedbacks() {
        APIGatewayProxyRequestEvent request = buildRequest("CUISINE_EXPERIENCE", 0, 20);
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        var anonymousFeedback = responseBody.content().stream()
                .filter(f -> "Anonymous".equals(f.userName()))
                .findFirst();

        assertTrue(anonymousFeedback.isPresent());
        assertEquals("Anonymous", anonymousFeedback.get().userName());
        assertEquals("", anonymousFeedback.get().userAvatarUrl());
    }

    // ===== HELPER METHODS =====

    private APIGatewayProxyRequestEvent buildRequest(String type, int page, int size) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "type", type,
                "page", String.valueOf(page),
                "size", String.valueOf(size)
        ));
        return request;
    }

    private PageFeedbackListResponse parseResponse(String body) {
        try {
            return objectMapper.readValue(body, PageFeedbackListResponse.class);
        } catch (Exception e) {
            System.out.println("Failed to parse response: " + e.getMessage());
            e.printStackTrace();
            fail("Failed to parse response: " + e.getMessage());
            return null;
        }
    }

    private void insertFeedback(String feedbackId, String locationId, int rating, String comment,
                                String type, String firstName, String avatarUrl, boolean isAnonymous) {
        try {
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("feedbackId", AttributeValue.builder().s(feedbackId).build());
            item.put("locationId", AttributeValue.builder().s(locationId).build());
            item.put("rating", AttributeValue.builder().n(String.valueOf(rating)).build());
            item.put("comment", AttributeValue.builder().s(comment).build());
            item.put("type", AttributeValue.builder().s(type).build());
            // Додаємо мілісекунди, щоб уникнути конфліктів сортування за часом
            item.put("createdAt", AttributeValue.builder().s(String.valueOf(System.currentTimeMillis())).build());
            item.put("firstName", AttributeValue.builder().s(firstName).build());
            item.put("avatarUrl", AttributeValue.builder().s(avatarUrl).build());
            item.put("isAnonymous", AttributeValue.builder().bool(isAnonymous).build());

            PutItemRequest putItemRequest = PutItemRequest.builder()
                    .tableName(tablePrefix + "-Feedback")
                    .item(item)
                    .build();

            dynamoDB.putItem(putItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to insert feedback: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void deleteFeedback(String feedbackId) {
        try {
            DeleteItemRequest deleteItemRequest = DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-Feedback")
                    .key(Map.of("feedbackId", AttributeValue.builder().s(feedbackId).build()))
                    .build();

            dynamoDB.deleteItem(deleteItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to delete feedback: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void deleteAllTestFeedbacks() {
        try {
            if (feedbackId1 != null) deleteFeedback(feedbackId1);
            if (feedbackId2 != null) deleteFeedback(feedbackId2);
            if (feedbackId3 != null) deleteFeedback(feedbackId3);
            if (feedbackId4 != null) deleteFeedback(feedbackId4);
            if (feedbackId5 != null) deleteFeedback(feedbackId5);
            if (feedbackId6 != null) deleteFeedback(feedbackId6);

            deleteFeedbacksByLocationId(TEST_LOCATION_ID);
            deleteFeedbacksByLocationId(TEST_LOCATION_ID_2);
        } catch (Exception e) {
            System.out.println("Warning: Failed to delete all test feedbacks: " + e.getMessage());
        }
    }

    private void deleteFeedbacksByLocationId(String locationId) {
        try {
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(tablePrefix + "-Feedback")
                    .indexName("locationId-index")
                    .keyConditionExpression("locationId = :locId")
                    .expressionAttributeValues(Map.of(
                            ":locId", AttributeValue.builder().s(locationId).build()
                    ))
                    .build();

            for (var item : dynamoDB.queryPaginator(queryRequest).items()) {
                String feedbackId = item.get("feedbackId").s();
                deleteFeedback(feedbackId);
            }
        } catch (Exception e) {
            System.out.println("Warning: Failed to delete feedbacks by locationId: " + e.getMessage());
        }
    }
}