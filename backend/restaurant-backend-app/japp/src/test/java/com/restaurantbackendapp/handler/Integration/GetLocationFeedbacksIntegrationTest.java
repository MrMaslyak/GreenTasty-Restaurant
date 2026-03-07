package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GetLocationFeedbacksIntegrationTest {

    // AWS Config
    private static String tablePrefix;

    // Test data constants
    private static final String TEST_LOCATION_ID = "loc-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String TEST_LOCATION_ID_2 = "loc-" + UUID.randomUUID().toString().substring(0, 8);

    // Test feedback IDs
    private static final String FB_CUISINE_1 = "fb-cuisine-1-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String FB_CUISINE_2 = "fb-cuisine-2-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String FB_CUISINE_3 = "fb-cuisine-3-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String FB_SERVICE_1 = "fb-service-1-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String FB_SERVICE_2 = "fb-service-2-" + UUID.randomUUID().toString().substring(0, 8);
    private static final String FB_OTHER_LOCATION = "fb-other-loc-" + UUID.randomUUID().toString().substring(0, 8);

    private static DynamoDbClient dynamoDB;
    private static GetLocationFeedbacksHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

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
            handler = new GetLocationFeedbacksHandler(tablePrefix, objectMapper, dynamoDB);

            // Mock Lambda Context and Logger
            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("setUp completed successfully");
            System.out.println("Using TABLE_PREFIX: " + tablePrefix);
            System.out.println("Using TEST_LOCATION_ID: " + TEST_LOCATION_ID);

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @BeforeEach
    void insertTestData() {
        try {
            // Insert CUISINE_EXPERIENCE feedbacks for TEST_LOCATION_ID
            insertFeedback(FB_CUISINE_1, TEST_LOCATION_ID, 5, "Excellent cuisine, loved every bite!", "CUISINE_EXPERIENCE", "John", "john-avatar.jpg", false);
            insertFeedback(FB_CUISINE_2, TEST_LOCATION_ID, 4, "Good food, nice flavors", "CUISINE_EXPERIENCE", "Jane", "jane-avatar.jpg", false);
            insertFeedback(FB_CUISINE_3, TEST_LOCATION_ID, 3, "Average food, nothing special", "CUISINE_EXPERIENCE", "Anonymous", "", true);

            // Insert SERVICE_QUALITY feedbacks for TEST_LOCATION_ID
            insertFeedback(FB_SERVICE_1, TEST_LOCATION_ID, 5, "Very fast service, staff was helpful", "SERVICE_QUALITY", "Mike", "mike-avatar.jpg", false);
            insertFeedback(FB_SERVICE_2, TEST_LOCATION_ID, 2, "Slow service, waited too long", "SERVICE_QUALITY", "Sarah", "sarah-avatar.jpg", false);

            // Insert feedback for different location
            insertFeedback(FB_OTHER_LOCATION, TEST_LOCATION_ID_2, 5, "Great experience here", "CUISINE_EXPERIENCE", "Bob", "bob-avatar.jpg", false);

            System.out.println("Test data inserted successfully");
        } catch (Exception e) {
            System.out.println("insertTestData FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("insertTestData FAILED: " + e.getMessage());
        }
    }

    @AfterEach
    void cleanupTestData() {
        try {
            deleteFeedback(FB_CUISINE_1);
            deleteFeedback(FB_CUISINE_2);
            deleteFeedback(FB_CUISINE_3);
            deleteFeedback(FB_SERVICE_1);
            deleteFeedback(FB_SERVICE_2);
            deleteFeedback(FB_OTHER_LOCATION);
            System.out.println("Test data cleaned up successfully");
        } catch (Exception e) {
            System.out.println("cleanupTestData FAILED: " + e.getClass().getName() + " - " + e.getMessage());
        }
    }

    @AfterAll
    static void tearDown() {
        dynamoDB.close();
        System.out.println("tearDown completed");
    }

    // ===== HAPPY PATH: FILTERING BY TYPE =====

    @Test
    @Order(1)
    @DisplayName("Should return feedbacks for location with type=CUISINE_EXPERIENCE")
    void shouldReturnCuisineExperienceFeedbacks() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(3, responseBody.numberOfElements());
        assertEquals(3, responseBody.totalElements());

        // Verify all returned feedbacks are CUISINE_EXPERIENCE type
        responseBody.content().forEach(feedback -> {
            assertEquals("CUISINE_EXPERIENCE", feedback.type());
            assertNotNull(feedback.id()); // Verify it has an ID
        });

        System.out.println("Test passed: Found " + responseBody.numberOfElements() + " CUISINE_EXPERIENCE feedbacks");
    }

    @Test
    @Order(2)
    @DisplayName("Should return feedbacks for location with type=SERVICE_QUALITY")
    void shouldReturnServiceQualityFeedbacks() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "SERVICE_QUALITY", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(2, responseBody.numberOfElements());
        assertEquals(2, responseBody.totalElements());

        // Verify all returned feedbacks are SERVICE_QUALITY type
        responseBody.content().forEach(feedback -> {
            assertEquals("SERVICE_QUALITY", feedback.type());
        });

        System.out.println("Test passed: Found " + responseBody.numberOfElements() + " SERVICE_QUALITY feedbacks");
    }

    // ===== FILTERING BY LOCATION ID =====

    @Test
    @Order(3)
    @DisplayName("Should correctly filter feedbacks by locationId")
    void shouldFilterByLocationId() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID_2, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID_2));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(1, responseBody.numberOfElements());
        assertEquals(1, responseBody.totalElements());
        assertEquals(FB_OTHER_LOCATION.substring(0, FB_OTHER_LOCATION.indexOf("-", 3)),
                     responseBody.content().get(0).id().substring(0, responseBody.content().get(0).id().indexOf("-", 3)));

        System.out.println("Test passed: Correctly filtered by location ID");
    }

    // ===== PAGINATION TESTS =====

    @Test
    @Order(4)
    @DisplayName("Should correctly apply pagination with page and size parameters")
    void shouldApplyPagination() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 1, 2);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(1, responseBody.numberOfElements()); // Last page has only 1 item
        assertEquals(3, responseBody.totalElements());
        assertEquals(2, responseBody.totalPages()); // 3 items / 2 per page = 2 pages
        assertEquals(1, responseBody.number()); // Page 1 (0-indexed)
        assertFalse(responseBody.first());
        assertTrue(responseBody.last());

        System.out.println("Test passed: Pagination working correctly");
    }

    @Test
    @Order(5)
    @DisplayName("Should return empty result when page is beyond available data")
    void shouldReturnEmptyResultForOutOfRangePage() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 10, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(0, responseBody.numberOfElements());
        assertEquals(3, responseBody.totalElements());
        assertTrue(responseBody.empty());

        System.out.println("Test passed: Out-of-range page handled correctly");
    }

    // ===== SORTING TESTS =====

    @Test
    @Order(6)
    @DisplayName("Should correctly apply sorting by rating descending")
    void shouldSortByRatingDescending() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 0, 20);
        request.setMultiValueQueryStringParameters(Map.of("sort", java.util.List.of("rate,desc")));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(3, responseBody.numberOfElements());

        // Verify sorted by rating descending
        assertEquals(5, responseBody.content().get(0).rate());
        assertEquals(4, responseBody.content().get(1).rate());
        assertEquals(3, responseBody.content().get(2).rate());

        System.out.println("Test passed: Sorting by rating descending works");
    }

    @Test
    @Order(7)
    @DisplayName("Should support multi-level sorting")
    void shouldSupportMultiLevelSorting() {
        // Arrange - request with multi-level sorting
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "SERVICE_QUALITY", 0, 20);
        request.setMultiValueQueryStringParameters(Map.of("sort", java.util.List.of("rate,desc", "date,asc")));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(2, responseBody.numberOfElements());

        // Verify sorting structure
        assertEquals(2, responseBody.pageable().sort().size());
        assertEquals("DESC", responseBody.pageable().sort().get(0).direction());
        assertEquals("rate", responseBody.pageable().sort().get(0).property());
        assertEquals("ASC", responseBody.pageable().sort().get(1).direction());
        assertEquals("date", responseBody.pageable().sort().get(1).property());

        System.out.println("Test passed: Multi-level sorting works");
    }

    // ===== EDGE CASES =====

    @Test
    @Order(8)
    @DisplayName("Should return empty result when no feedbacks exist for location")
    void shouldReturnEmptyResultWhenNoFeedbacksExist() {
        // Arrange
        String nonExistentLocation = "loc-nonexistent-" + UUID.randomUUID().toString().substring(0, 8);
        APIGatewayProxyRequestEvent request = buildRequest(nonExistentLocation, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", nonExistentLocation));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertEquals(0, responseBody.numberOfElements());
        assertEquals(0, responseBody.totalElements());
        assertTrue(responseBody.empty());

        System.out.println("Test passed: Empty result handled correctly");
    }

    // ===== ERROR CASES =====

    @Test
    @Order(9)
    @DisplayName("Should return HTTP 400 when type query parameter is missing")
    void shouldReturn400WhenTypeMissing() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("page", "0", "size", "20"));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));

        System.out.println("Test passed: Missing type parameter returns 400");
    }

    @Test
    @Order(10)
    @DisplayName("Should return HTTP 400 when type query parameter is invalid")
    void shouldReturn400WhenTypeInvalid() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "INVALID_TYPE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));

        System.out.println("Test passed: Invalid type parameter returns 400");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(11)
    @DisplayName("Should include correct CORS headers in the response")
    void shouldIncludeCorsHeaders() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));

        System.out.println("Test passed: CORS headers present");
    }

    @Test
    @Order(12)
    @DisplayName("Should correctly map all feedback attributes")
    void shouldCorrectlyMapFeedbackAttributes() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertTrue(responseBody.numberOfElements() > 0);

        // Verify first feedback has all expected attributes
        var feedback = responseBody.content().get(0);
        assertNotNull(feedback.id());
        assertNotNull(feedback.rate());
        assertTrue(feedback.rate() > 0);
        assertNotNull(feedback.comment());
        assertNotNull(feedback.userName());
        assertNotNull(feedback.userAvatarUrl());
        assertNotNull(feedback.date());
        assertEquals("CUISINE_EXPERIENCE", feedback.type());

        System.out.println("Test passed: All feedback attributes mapped correctly");
    }

    @Test
    @Order(13)
    @DisplayName("Should handle anonymous feedbacks correctly")
    void shouldHandleAnonymousFeedbacks() {
        // Arrange
        APIGatewayProxyRequestEvent request = buildRequest(TEST_LOCATION_ID, "CUISINE_EXPERIENCE", 0, 20);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", TEST_LOCATION_ID));

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody());

        assertNotNull(responseBody);
        assertTrue(responseBody.numberOfElements() > 0);

        // Find the anonymous feedback
        var anonymousFeedback = responseBody.content().stream()
                .filter(f -> "Anonymous".equals(f.userName()))
                .findFirst();

        assertTrue(anonymousFeedback.isPresent());
        assertEquals("Anonymous", anonymousFeedback.get().userName());
        assertEquals("", anonymousFeedback.get().userAvatarUrl());

        System.out.println("Test passed: Anonymous feedbacks handled correctly");
    }

    // ===== HELPER METHODS =====

    private void insertFeedback(String feedbackId, String locationId, int rating, String comment,
                                String type, String firstName, String avatarUrl, boolean isAnonymous) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s(feedbackId).build());
        item.put("locationId", AttributeValue.builder().s(locationId).build());
        item.put("rating", AttributeValue.builder().n(String.valueOf(rating)).build());
        item.put("comment", AttributeValue.builder().s(comment).build());
        item.put("createdAt", AttributeValue.builder().s("2026-03-07T10:00:00Z").build());
        item.put("type", AttributeValue.builder().s(type).build());
        item.put("isAnonymous", AttributeValue.builder().bool(isAnonymous).build());

        if (!isAnonymous) {
            item.put("firstName", AttributeValue.builder().s(firstName).build());
            item.put("avatarUrl", AttributeValue.builder().s(avatarUrl).build());
        }

        dynamoDB.putItem(
                PutItemRequest.builder()
                        .tableName(tablePrefix + "-Feedback")
                        .item(item)
                        .build()
        );
    }

    private void deleteFeedback(String feedbackId) {
        try {
            dynamoDB.deleteItem(
                    DeleteItemRequest.builder()
                            .tableName(tablePrefix + "-Feedback")
                            .key(Map.of("feedbackId", AttributeValue.builder().s(feedbackId).build()))
                            .build()
            );
        } catch (Exception e) {
            System.out.println("Could not delete feedback: " + feedbackId + " - " + e.getMessage());
        }
    }

    private APIGatewayProxyRequestEvent buildRequest(String locationId, String type, int page, int size) {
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
}
