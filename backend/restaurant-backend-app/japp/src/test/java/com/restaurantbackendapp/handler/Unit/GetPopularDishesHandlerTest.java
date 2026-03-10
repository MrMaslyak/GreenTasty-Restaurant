package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetPopularDishesHandler;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetPopularDishesHandler Unit Tests")
public class GetPopularDishesHandlerTest {

    private static final String TABLE_PREFIX = "test";
    private static final String SIGNED_URL_PREFIX = "https://s3.signed/";

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger lambdaLogger;

    @Mock
    private S3Service s3Service;

    private ObjectMapper objectMapper;
    private GetPopularDishesHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
        lenient().when(s3Service.generateSignedUrl(any())).thenAnswer(inv -> SIGNED_URL_PREFIX + inv.getArgument(0));
        objectMapper = new ObjectMapper();
        handler = new GetPopularDishesHandler(objectMapper, dynamoDB, TABLE_PREFIX, s3Service);
    }

    // ===== HAPPY PATH =====

    @Test
    @DisplayName("Should return 200 with popular dishes sorted by orderCount descending")
    void shouldReturn200WithDishesSortedByOrderCount() throws IOException {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-1", "Pasta", "12.50", "300", "pasta.jpg", 15),
                createDishItem("dish-2", "Steak", "35.00", "500", "steak.jpg", 50),
                createDishItem("dish-3", "Salad", "8.00", "200", "salad.jpg", 20)
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());
        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());

        assertEquals(3, dishes.length);
        // Verify sorted descending by orderCount: Steak(50) > Salad(20) > Pasta(15)
        assertEquals("dish-2", dishes[0].id());
        assertEquals("dish-3", dishes[1].id());
        assertEquals("dish-1", dishes[2].id());
    }

    @Test
    @DisplayName("Should return at most 4 dishes even when more than 4 popular dishes exist")
    void shouldReturnAtMost4Dishes() throws IOException {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-1", "Dish1", "10.00", "200", "d1.jpg", 100),
                createDishItem("dish-2", "Dish2", "11.00", "210", "d2.jpg", 90),
                createDishItem("dish-3", "Dish3", "12.00", "220", "d3.jpg", 80),
                createDishItem("dish-4", "Dish4", "13.00", "230", "d4.jpg", 70),
                createDishItem("dish-5", "Dish5", "14.00", "240", "d5.jpg", 60)
        )).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(4, dishes.length, "Should be capped at 4 dishes");
    }

    @Test
    @DisplayName("Should return exactly 4 top dishes when 5 popular dishes exist")
    void shouldReturnTop4ByOrderCount() throws IOException {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-a", "A", "10.00", "200", "a.jpg", 11),
                createDishItem("dish-b", "B", "10.00", "200", "b.jpg", 12),
                createDishItem("dish-c", "C", "10.00", "200", "c.jpg", 50),
                createDishItem("dish-d", "D", "10.00", "200", "d.jpg", 30),
                createDishItem("dish-e", "E", "10.00", "200", "e.jpg", 20)
        )).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(4, dishes.length);
        // Top 4: dish-c(50), dish-d(30), dish-e(20), dish-b(12)
        assertEquals("dish-c", dishes[0].id());
        assertEquals("dish-d", dishes[1].id());
        assertEquals("dish-e", dishes[2].id());
        assertEquals("dish-b", dishes[3].id());
    }

    @Test
    @DisplayName("Should return 200 with empty list when no dishes meet popularity threshold")
    void shouldReturn200WithEmptyListWhenNoDishesArePopular() throws IOException {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(Collections.emptyList())
                .build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(0, dishes.length);
    }

    @Test
    @DisplayName("Should correctly map all dish attributes including signed S3 URL")
    void shouldCorrectlyMapDishAttributes() throws IOException {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-1", "Lobster", "68.50", "450", "dishes/lobster.jpg", 25)
        )).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(1, dishes.length);

        DishResponse dish = dishes[0];
        assertEquals("dish-1", dish.id());
        assertEquals("Lobster", dish.name());
        assertEquals(68.50, dish.price());
        assertEquals(450, dish.weight());
        assertEquals(SIGNED_URL_PREFIX + "dishes/lobster.jpg", dish.imageUrl());
    }

    @Test
    @DisplayName("Should generate signed URL via S3Service for each dish")
    void shouldGenerateSignedUrlForEachDish() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-1", "Dish1", "10.00", "200", "img1.jpg", 15),
                createDishItem("dish-2", "Dish2", "11.00", "210", "img2.jpg", 20)
        )).build());

        
        handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        verify(s3Service, times(2)).generateSignedUrl(any());
    }

    // ===== FILTER EXPRESSION VALIDATION =====

    @Test
    @DisplayName("Should apply filter expression with popularity threshold in scan request")
    void shouldApplyPopularityThresholdFilter() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(Collections.emptyList()).build());

        
        handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        verify(dynamoDB).scan(argThat((ScanRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems") &&
                        req.filterExpression() != null &&
                        req.filterExpression().contains("orderCount") &&
                        req.expressionAttributeValues().containsKey(":threshold")
        ));
    }

    @Test
    @DisplayName("Should use correct table name in scan request")
    void shouldUseCorrectTableName() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(Collections.emptyList()).build());

        
        handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        verify(dynamoDB).scan(argThat((ScanRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems")
        ));
    }

    // ===== EDGE CASES =====

    @Test
    @DisplayName("Should handle dish with null orderCount gracefully (treat as 0)")
    void shouldHandleDishWithNullOrderCount() throws IOException {
        Map<String, AttributeValue> dishNoCount = new HashMap<>();
        dishNoCount.put("dishId", AttributeValue.builder().s("dish-nocount").build());
        dishNoCount.put("name", AttributeValue.builder().s("Mystery Dish").build());
        dishNoCount.put("price", AttributeValue.builder().n("9.00").build());
        dishNoCount.put("weight", AttributeValue.builder().n("100").build());
        dishNoCount.put("dishUrl", AttributeValue.builder().s("mystery.jpg").build());

        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                dishNoCount,
                createDishItem("dish-normal", "Normal", "10.00", "200", "normal.jpg", 20)
        )).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        // dish-normal(20) should come first
        assertEquals("dish-normal", dishes[0].id());
        assertEquals("dish-nocount", dishes[1].id());
    }

    @Test
    @DisplayName("Should return exactly 1 dish when only 1 popular dish exists")
    void shouldReturnOneDishWhenOnlyOnePassed() throws IOException {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createDishItem("dish-only", "OnlyDish", "15.00", "300", "only.jpg", 10)
        )).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(1, dishes.length);
        assertEquals("dish-only", dishes[0].id());
    }

    // ===== ERROR HANDLING =====

    @Test
    @DisplayName("Should return 500 when DynamoDB throws exception")
    void shouldReturn500WhenDynamoDbThrowsException() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(new RuntimeException("DynamoDB unavailable"));

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
    }

    @Test
    @DisplayName("Should log error when DynamoDB throws exception")
    void shouldLogErrorWhenDynamoDbFails() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(new RuntimeException("Timeout"));

        
        handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        verify(lambdaLogger).log(contains("ERROR"));
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(Collections.emptyList()).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
    }

    @Test
    @DisplayName("Should return response body as a valid JSON array")
    void shouldReturnValidJsonArray() {
        
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder()
                .items(Collections.emptyList()).build());

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        
        assertNotNull(response.getBody());
        assertTrue(response.getBody().startsWith("["));
        assertTrue(response.getBody().endsWith("]"));
        assertDoesNotThrow(() -> objectMapper.readValue(response.getBody(), DishResponse[].class));
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Handler should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/dishes/popular", handler.path());
    }

    // ===== HELPERS =====

    private Map<String, AttributeValue> createDishItem(String dishId, String name, String price,
                                                       String weight, String dishUrl, int orderCount) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("dishId", AttributeValue.builder().s(dishId).build());
        item.put("name", AttributeValue.builder().s(name).build());
        item.put("price", AttributeValue.builder().n(price).build());
        item.put("weight", AttributeValue.builder().n(weight).build());
        item.put("dishUrl", AttributeValue.builder().s(dishUrl).build());
        item.put("orderCount", AttributeValue.builder().n(String.valueOf(orderCount)).build());
        return item;
    }

    private DishResponse[] parseResponse(String body) {
        try {
            return objectMapper.readValue(body, DishResponse[].class);
        } catch (IOException e) {
            fail("Failed to parse response: " + e.getMessage());
            return new DishResponse[0];
        }
    }
}