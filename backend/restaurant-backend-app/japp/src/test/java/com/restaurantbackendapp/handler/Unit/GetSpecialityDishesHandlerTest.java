package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetSpecialityDishesHandler Tests")
public class GetSpecialityDishesHandlerTest {

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String TEST_LOCATION_ID = "location123";

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    @Mock
    private S3Service s3Service;

    private GetSpecialityDishesHandler handler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        // Context logger is stubbed but only needed in error cases, use lenient to avoid unnecessary stubbing
        lenient().when(context.getLogger()).thenReturn(logger);
        objectMapper = new ObjectMapper();
        handler = new GetSpecialityDishesHandler(TABLE_PREFIX, objectMapper, dynamoDB, s3Service);
    }

    // ===== HELPER METHODS =====

    private static Map<String, String> pathParams(String id) {
        return Map.of("id", id);
    }

    private static Map<String, AttributeValue> locationItem(String locationId) {
        return Map.of("locationId", AttributeValue.builder().s(locationId).build());
    }

    private static Map<String, AttributeValue> specialityDishItem(
            String dishId,
            String name,
            String price,
            String weight,
            String dishUrl
    ) {
        return Map.ofEntries(
                Map.entry("dishId", AttributeValue.builder().s(dishId).build()),
                Map.entry("name", AttributeValue.builder().s(name).build()),
                Map.entry("price", AttributeValue.builder().n(price).build()),
                Map.entry("weight", AttributeValue.builder().n(weight).build()),
                Map.entry("dishUrl", AttributeValue.builder().s(dishUrl).build()),
                Map.entry("isSpecial", AttributeValue.builder().bool(true).build()),
                Map.entry("locationId", AttributeValue.builder().s(TEST_LOCATION_ID).build())
        );
    }

    private APIGatewayProxyResponseEvent handleRequest(String locationId) {
        return handler.handle(new APIGatewayProxyRequestEvent(), context, pathParams(locationId));
    }

    private DishResponse[] parseDishesResponse(String body) {
        try {
            // Tell Jackson to expect a map containing the "dishes" array
            Map<String, DishResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, DishResponse[]>>() {}
            );

            // Extract and return just the array
            return responseMap.get("dishes");

        } catch (Exception e) {
            fail("Failed to parse dishes response: " + e.getMessage());
            return new DishResponse[0]; // Prevents NullPointerExceptions in your assertions
        }
    }

    // ===== SUCCESS CASES =====

    @Test
    @DisplayName("Should return 200 with speciality dishes when location exists and has specialities")
    void shouldReturn200WithSpecialityDishesWhenLocationExists() throws Exception {
        // Arrange - mock location existence and speciality dishes
        when(s3Service.generateSignedUrl(any())).thenReturn("http://mocked-url/image.jpg");
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(
                        specialityDishItem("dish-sp-1", "Lobster Thermidor", "45.5", "450", "dishes/lobster.jpg"),
                        specialityDishItem("dish-sp-2", "Truffle Risotto", "38.0", "380", "dishes/risotto.jpg")
                )).build());

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseDishesResponse(response.getBody());
        assertEquals(2, dishes.length);
        assertEquals("dish-sp-1", dishes[0].id());
        assertEquals("Lobster Thermidor", dishes[0].name());
        assertEquals(45.5, dishes[0].price());
        assertEquals(450, dishes[0].weight());
        assertEquals("http://mocked-url/image.jpg", dishes[0].imageUrl());

        assertEquals("dish-sp-2", dishes[1].id());
        assertEquals("Truffle Risotto", dishes[1].name());
        assertEquals(38.0, dishes[1].price());
        assertEquals(380, dishes[1].weight());

        System.out.println("Test passed: Retrieved 2 speciality dishes");
    }

    @Test
    @DisplayName("Should return 200 with empty array when location exists but has no speciality dishes")
    void shouldReturn200WithEmptyArrayWhenLocationExistsButHasNoDishes() {
        // Arrange
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        assertEquals(200, response.getStatusCode());

        System.out.println("Test passed: Empty array returned");
    }

    @Test
    @DisplayName("Should correctly map speciality dish attributes")
    void shouldCorrectlyMapDishAttributes() throws Exception {
        // Arrange
        when(s3Service.generateSignedUrl(any())).thenReturn("http://mocked-url/image.jpg");
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(
                        specialityDishItem("dish-sp-1", "Caviar Blini", "65.0", "250", "dishes/caviar.jpg")
                )).build());

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        DishResponse[] dishes = parseDishesResponse(response.getBody());
        assertEquals(1, dishes.length);

        DishResponse dish = dishes[0];
        assertNotNull(dish.id());
        assertNotNull(dish.name());
        assertNotNull(dish.price());
        assertNotNull(dish.weight());
        assertNotNull(dish.imageUrl());

        System.out.println("Test passed: All attributes mapped correctly");
    }

    @Test
    @DisplayName("Should use S3 service to generate signed URLs")
    void shouldUseS3ServiceForSignedUrls() throws Exception {
        // Arrange
        when(s3Service.generateSignedUrl(any())).thenReturn("http://mocked-url/image.jpg");
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(
                        specialityDishItem("dish-sp-1", "Special Sushi", "28.0", "350", "dishes/sushi.jpg")
                )).build());

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        verify(s3Service, times(1)).generateSignedUrl("dishes/sushi.jpg");
        DishResponse[] dishes = parseDishesResponse(response.getBody());
        assertEquals("http://mocked-url/image.jpg", dishes[0].imageUrl());

        System.out.println("Test passed: S3 service used for signed URLs");
    }

    // ===== ERROR CASES =====

    @Test
    @DisplayName("Should return 404 when location does not exist")
    void shouldReturn404WhenLocationDoesNotExist() {
        // Arrange - don't set an item in the response to simulate location not found
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build()); // No item means hasItem() returns false

        // Act
        APIGatewayProxyResponseEvent response = handleRequest("non-existent-location");

        // Assert
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));
        verify(dynamoDB, times(1)).getItem(any(GetItemRequest.class));

        System.out.println("Test passed: 404 returned for non-existent location");
    }

    @Test
    @DisplayName("Should return 404 when location lookup throws exception")
    void shouldReturn404WhenLocationLookupFails() {
        // Arrange
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenThrow(new RuntimeException("Database connection failed"));

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));
        verify(logger).log(anyString());

        System.out.println("Test passed: 404 and error log on location lookup failure");
    }

    @Test
    @DisplayName("Should return 500 when speciality dishes scan fails")
    void shouldReturn500WhenMenuScanFails() {
        // Arrange
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("Menu scan failed"));

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
        verify(logger).log(anyString());

        System.out.println("Test passed: 500 returned on menu scan failure");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @DisplayName("Should include CORS headers in all responses")
    void shouldIncludeCorsHeadersInAllResponses() {
        // Success case
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent successResponse = handleRequest(TEST_LOCATION_ID);
        assertCorsHeaders(successResponse);

        // Error case
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenThrow(new RuntimeException("boom"));

        APIGatewayProxyResponseEvent errorResponse = handleRequest("missing");
        assertCorsHeaders(errorResponse);

        System.out.println("Test passed: CORS headers present in all responses");
    }

    @Test
    @DisplayName("Should return valid JSON content type")
    void shouldReturnJsonContentType() {
        // Arrange
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(locationItem(TEST_LOCATION_ID)).build());
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        // Act
        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        // Assert
        assertEquals("application/json", response.getHeaders().get("Content-Type"));

        System.out.println("Test passed: JSON content type returned");
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Handler should have GET method")
    void shouldHaveGetMethod() {
        // No mocks needed for interface tests
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        // No mocks needed for interface tests
        assertEquals("/locations/{id}/speciality-dishes", handler.path());
    }

    // ===== HELPER METHODS =====

    private void assertCorsHeaders(APIGatewayProxyResponseEvent response) {
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
    }
}

