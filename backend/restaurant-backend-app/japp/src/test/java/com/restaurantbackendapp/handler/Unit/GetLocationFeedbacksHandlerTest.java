package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.dynamodb.paginators.QueryIterable;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetLocationFeedbacksHandler Tests")
public class GetLocationFeedbacksHandlerTest {

    @Mock
    private DynamoDbClient dynamoDbClient;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger lambdaLogger;

    @Mock
    private QueryIterable queryIterable;

    @Mock
    private S3Service s3Service;

    private ObjectMapper objectMapper;
    private GetLocationFeedbacksHandler handler;
    private final String TEST_TABLE_PREFIX = "test-prefix";
    private final String TEST_LOCATION_ID = "location123";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new GetLocationFeedbacksHandler(TEST_TABLE_PREFIX, objectMapper, dynamoDbClient, s3Service);
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
    }

    // ========== SUCCESS CASE TESTS ==========

    @Test
    @DisplayName("Should successfully fetch feedbacks with CUISINE_EXPERIENCE type")
    void testHandleWithCuisineExperienceType() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb1", 5, "Excellent food", "John Doe", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 4, "Great taste", "Jane Smith", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("\"content\""));

        verify(dynamoDbClient).queryPaginator(any(QueryRequest.class));
    }

    @Test
    @DisplayName("Should successfully fetch feedbacks with SERVICE_QUALITY type")
    void testHandleWithServiceQualityType() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "SERVICE_QUALITY", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb3", 4, "Fast service", "Mike Johnson", "avatar3.jpg", "2026-03-03", "SERVICE_QUALITY")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(1, responseBody.numberOfElements());
        assertEquals("SERVICE_QUALITY", responseBody.content().get(0).type());
    }

    @Test
    @DisplayName("Should apply pagination with custom page and size parameters")
    void testHandleWithPagination() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "1", "size", "5"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            mockFeedbacks.add(new FeedbackByLocationResponse(
                "fb" + i,
                (i % 5) + 1,
                "Comment " + i,
                "User " + i,
                "avatar" + i + ".jpg",
                "2026-03-0" + ((i % 9) + 1),
                "CUISINE_EXPERIENCE"
            ));
        }

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(5, responseBody.numberOfElements()); // Second page with 5 items
        assertEquals(1, responseBody.number()); // Page number is 1
        assertEquals(2, responseBody.totalPages()); // Total pages (10 items / 5 per page = 2)
        assertEquals(10, responseBody.totalElements()); // Total elements
        assertFalse(responseBody.first());
        assertTrue(responseBody.last());
    }

    @Test
    @DisplayName("Should apply sorting by rating descending")
    void testHandleWithSortingByRatingDescending() throws IOException {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));
        request.setMultiValueQueryStringParameters(Map.of("sort", List.of("rate,desc")));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb1", 3, "Average", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Excellent", "User 2", "avatar2.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 4, "Good", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(3, responseBody.numberOfElements());

        assertEquals(5, responseBody.content().get(0).rate());
        assertEquals(4, responseBody.content().get(1).rate());
        assertEquals(3, responseBody.content().get(2).rate());

        assertEquals(1, responseBody.pageable().sort().size());
        assertEquals("DESC", responseBody.pageable().sort().get(0).direction());
        assertEquals("rate", responseBody.pageable().sort().get(0).property());
    }

    @Test
    @DisplayName("Should apply multi-level sorting (rate desc, then date asc)")
    void testHandleWithMultiLevelSorting() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));
        request.setMultiValueQueryStringParameters(Map.of("sort", List.of("rate,desc", "date,asc")));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb1", 5, "Excellent 1", "User 1", "avatar1.jpg", "2026-03-02", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb2", 5, "Excellent 2", "User 2", "avatar2.jpg", "2026-03-01", "CUISINE_EXPERIENCE"),
            new FeedbackByLocationResponse("fb3", 4, "Good", "User 3", "avatar3.jpg", "2026-03-03", "CUISINE_EXPERIENCE")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);

        assertEquals(5, responseBody.content().get(0).rate());
        assertEquals("2026-03-01", responseBody.content().get(0).date());
        assertEquals(5, responseBody.content().get(1).rate());
        assertEquals("2026-03-02", responseBody.content().get(1).date());
        assertEquals(4, responseBody.content().get(2).rate());
    }

    // ========== VALIDATION ERROR TESTS ==========

    @Test
    @DisplayName("Should return 400 when type query parameter is missing")
    void testHandleMissingTypeParameter() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));

        verify(dynamoDbClient, never()).queryPaginator(any(QueryRequest.class));
    }

    @Test
    @DisplayName("Should return 400 when type query parameter is invalid")
    void testHandleInvalidTypeParameter() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "INVALID_TYPE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    @Test
    @DisplayName("Should return 400 when type is empty string")
    void testHandleEmptyTypeParameter() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    // ========== EDGE CASE TESTS ==========

    @Test
    @DisplayName("Should handle null queryStringParameters")
    void testHandleNullQueryStringParameters() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(null);

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    @Test
    @DisplayName("Should handle empty DynamoDB response")
    void testHandleEmptyDynamoDbResponse() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        mockDynamoDbResponse(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(0, responseBody.numberOfElements());
        assertEquals(0, responseBody.totalElements());
        assertTrue(responseBody.empty());
        assertTrue(responseBody.first());
        assertTrue(responseBody.last());
    }

    @Test
    @DisplayName("Should handle page number larger than available pages")
    void testHandlePageNumberLargerThanAvailablePages() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "100", "size", "10"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb1", 5, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(0, responseBody.numberOfElements()); // Empty page
        assertEquals(1, responseBody.totalElements());
        assertFalse(responseBody.first());
        assertTrue(responseBody.last());
    }

    @Test
    @DisplayName("Should handle negative page parameter (should default to 0)")
    void testHandleNegativePageParameter() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "-1", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = List.of(
            new FeedbackByLocationResponse("fb1", 5, "Comment 1", "User 1", "avatar1.jpg", "2026-03-01", "CUISINE_EXPERIENCE")
        );

        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(0, responseBody.number()); // Page 0
        assertTrue(responseBody.first());
    }

    @Test
    @DisplayName("Should use default size (20) when size parameter is invalid")
    void testHandleInvalidSizeParameter() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "invalid"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = createMockFeedbacks(25);
        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(20, responseBody.size());
    }

    @Test
    @DisplayName("Should use default size (20) when size parameter is zero or negative")
    void testHandleZeroOrNegativeSizeParameter() throws IOException {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "-5"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = createMockFeedbacks(30);
        mockDynamoDbResponse(mockFeedbacks);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        // Assert
        assertEquals(200, response.getStatusCode());
        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(20, responseBody.size());
    }

    // ========== ERROR HANDLING TESTS ==========

    @Test
    @DisplayName("Should return 500 when DynamoDbClient throws exception")
    void testHandleDynamoDbException() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        when(dynamoDbClient.queryPaginator(any(QueryRequest.class)))
            .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));

        verify(context.getLogger()).log(contains("ERROR"));
    }

    @Test
    @DisplayName("Should return 500 when DynamoDbAccessDenied exception occurs")
    void testHandleDynamoDbAccessDeniedException() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        when(dynamoDbClient.queryPaginator(any(QueryRequest.class)))
            .thenThrow(new RuntimeException("Access Denied - DynamoDB"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(500, response.getStatusCode());
    }

    // ========== PAGINATION BOUNDARY TESTS ==========

    @Test
    @DisplayName("Should correctly calculate totalPages")
    void testCalculateTotalPages() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "7"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        // Create 23 feedbacks - should result in 4 pages (7, 7, 7, 2)
        List<FeedbackByLocationResponse> mockFeedbacks = createMockFeedbacks(23);
        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(4, responseBody.totalPages());
        assertTrue(responseBody.first());
        assertFalse(responseBody.last());
    }

    @Test
    @DisplayName("Should set isLast correctly on last page")
    void testIsLastPageIndicator() throws IOException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "3", "size", "7"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        List<FeedbackByLocationResponse> mockFeedbacks = createMockFeedbacks(23);
        mockDynamoDbResponse(mockFeedbacks);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        PageFeedbackListResponse responseBody = parseResponse(response.getBody(), PageFeedbackListResponse.class);
        assertEquals(3, responseBody.number());
        assertEquals(2, responseBody.numberOfElements());
        assertFalse(responseBody.first());
        assertTrue(responseBody.last());
    }

    // ========== RESPONSE HEADERS TESTS ==========

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void testResponseIncludesCorsHeaders() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20"));

        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        mockDynamoDbResponse(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
    }

    // ========== HELPER METHODS ==========

    private void mockDynamoDbResponse(List<FeedbackByLocationResponse> feedbacks) {
        List<Map<String, AttributeValue>> items = new ArrayList<>();

        for (FeedbackByLocationResponse feedback : feedbacks) {
            Map<String, AttributeValue> item = createAttributeValueMap(feedback);
            items.add(item);
        }

        // queryIterable.items() returns an Iterable, we provide a list which implements Iterable
        when(queryIterable.items()).thenReturn(items::iterator);
        when(dynamoDbClient.queryPaginator(any(QueryRequest.class))).thenReturn(queryIterable);
    }

    private Map<String, AttributeValue> createAttributeValueMap(FeedbackByLocationResponse feedback) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("feedbackId", AttributeValue.builder().s(feedback.id()).build());
        item.put("rating", AttributeValue.builder().n(String.valueOf(feedback.rate())).build());
        item.put("comment", AttributeValue.builder().s(feedback.comment()).build());
        item.put("createdAt", AttributeValue.builder().s(feedback.date()).build());
        item.put("type", AttributeValue.builder().s(feedback.type()).build());

        if ("Anonymous".equals(feedback.userName())) {
            item.put("isAnonymous", AttributeValue.builder().bool(true).build());
        } else {
            item.put("isAnonymous", AttributeValue.builder().bool(false).build());
            item.put("firstName", AttributeValue.builder().s(feedback.userName()).build());
            item.put("avatarUrl", AttributeValue.builder().s(feedback.userAvatarUrl()).build());
        }

        return item;
    }

    private <T> T parseResponse(String body, Class<T> tClass) {
        try {
            return objectMapper.readValue(body, tClass);
        } catch (IOException e) {
            throw new RuntimeException("Failed to parse response: " + e.getMessage(), e);
        }
    }

    private List<FeedbackByLocationResponse> createMockFeedbacks(int count) {
        List<FeedbackByLocationResponse> feedbacks = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            feedbacks.add(new FeedbackByLocationResponse(
                "fb" + i,
                (i % 5) + 1,
                "Comment " + i,
                "User " + i,
                "avatar" + i + ".jpg",
                "2026-03-0" + ((i % 9) + 1),
                "CUISINE_EXPERIENCE"
            ));
        }
        return feedbacks;
    }
}
