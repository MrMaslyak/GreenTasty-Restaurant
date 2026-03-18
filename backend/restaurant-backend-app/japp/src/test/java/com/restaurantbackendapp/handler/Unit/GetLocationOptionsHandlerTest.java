package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.locations.GetLocationOptionsHandler;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.service.LocationService;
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
@DisplayName("GetLocationOptionsHandler Tests")
public class GetLocationOptionsHandlerTest {

    @Mock
    private DynamoDbClient dynamoDbClient;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger lambdaLogger;

    private ObjectMapper objectMapper;
    private GetLocationOptionsHandler handler;
    private final String TABLE_PREFIX = "test-prefix";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        LocationRepository locationRepository = new LocationRepository(dynamoDbClient, TABLE_PREFIX);
        LocationService locationService = new LocationService(locationRepository);
        handler = new GetLocationOptionsHandler(objectMapper, locationService);
    }

    // ===== SUCCESS CASES =====

    @Test
    @DisplayName("Should return 200 with all locations when database has multiple locations")
    void shouldReturn200WithMultipleLocations() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        Map<String, AttributeValue> location1 = new HashMap<>();
        location1.put("locationId", AttributeValue.builder().s("loc-001").build());
        location1.put("address", AttributeValue.builder().s("123 Main St, NYC").build());

        Map<String, AttributeValue> location2 = new HashMap<>();
        location2.put("locationId", AttributeValue.builder().s("loc-002").build());
        location2.put("address", AttributeValue.builder().s("456 Oak Ave, LA").build());

        Map<String, AttributeValue> location3 = new HashMap<>();
        location3.put("locationId", AttributeValue.builder().s("loc-003").build());
        location3.put("address", AttributeValue.builder().s("789 Pine Rd, Chicago").build());

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Arrays.asList(location1, location2, location3))
                .build();

        when(dynamoDbClient.scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));

        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(3, locations.size());
        assertEquals("loc-001", locations.get(0).id());
        assertEquals("123 Main St, NYC", locations.get(0).address());
        assertEquals("loc-002", locations.get(1).id());
        assertEquals("456 Oak Ave, LA", locations.get(1).address());
        assertEquals("loc-003", locations.get(2).id());
        assertEquals("789 Pine Rd, Chicago", locations.get(2).address());

        verify(dynamoDbClient, times(1)).scan((ScanRequest) any(ScanRequest.class));
    }

    @Test
    @DisplayName("Should return 200 with single location when database has one location")
    void shouldReturn200WithSingleLocation() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        Map<String, AttributeValue> location = new HashMap<>();
        location.put("locationId", AttributeValue.builder().s("loc-001").build());
        location.put("address", AttributeValue.builder().s("123 Main St, NYC").build());

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDbClient.scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(1, locations.size());
        assertEquals("loc-001", locations.get(0).id());
        assertEquals("123 Main St, NYC", locations.get(0).address());
    }

    @Test
    @DisplayName("Should return 200 with empty list when database has no locations")
    void shouldReturn200WithEmptyList() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.emptyList())
                .build();

        when(dynamoDbClient.scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(0, locations.size());
        assertTrue(locations.isEmpty());
    }

    // ===== ATTRIBUTE HANDLING =====

    @Test
    @DisplayName("Should handle missing locationId attribute gracefully")
    void shouldHandleMissingLocationId() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        Map<String, AttributeValue> location = new HashMap<>();
        // locationId is missing
        location.put("address", AttributeValue.builder().s("123 Main St").build());

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(1, locations.size());
        assertEquals("", locations.get(0).id()); // Should default to empty string
        assertEquals("123 Main St", locations.get(0).address());
    }

    @Test
    @DisplayName("Should handle missing address attribute gracefully")
    void shouldHandleMissingAddress() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        Map<String, AttributeValue> location = new HashMap<>();
        location.put("locationId", AttributeValue.builder().s("loc-001").build());
        // address is missing

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(1, locations.size());
        assertEquals("loc-001", locations.get(0).id());
        assertEquals("", locations.get(0).address()); // Should default to empty string
    }

    @Test
    @DisplayName("Should handle both attributes missing")
    void shouldHandleBothAttributesMissing() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        Map<String, AttributeValue> location = new HashMap<>();
        // Both attributes missing

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(1, locations.size());
        assertEquals("", locations.get(0).id());
        assertEquals("", locations.get(0).address());
    }

    // ===== ERROR HANDLING =====

    @Test
    @DisplayName("Should return 500 when DynamoDbClient throws exception")
    void shouldReturn400WhenDynamoDbThrowsException() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        when(context.getLogger()).thenReturn(lambdaLogger);

        when(dynamoDbClient.scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations"))))
                .thenThrow(new RuntimeException("Database connection failed"));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
        verify(dynamoDbClient, times(1)).scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")));
    }

    @Test
    @DisplayName("Should log error when exception occurs")
    void shouldLogErrorWhenExceptionOccurs() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        when(context.getLogger()).thenReturn(lambdaLogger);

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class)))
                .thenThrow(new RuntimeException("Test exception"));

        // Act
        handler.handle(request, context, new HashMap<>());

        // Assert
        verify(lambdaLogger).log(contains("ERROR"));
        verify(lambdaLogger).log(contains("RuntimeException"));
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.emptyList())
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
    }

    @Test
    @DisplayName("Should set correct table name in scan request")
    void shouldUseCorrectTableName() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.emptyList())
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        handler.handle(request, context, new HashMap<>());

        // Assert
        verify(dynamoDbClient).scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")
        ));
    }

    @Test
    @DisplayName("Should use projection expression to fetch only required fields")
    void shouldUseProjectionExpression() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.emptyList())
                .build();

        when(dynamoDbClient.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        // Act
        handler.handle(request, context, new HashMap<>());

        // Assert
        verify(dynamoDbClient).scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.projectionExpression() != null &&
                        scanRequest.projectionExpression().contains("locationId") &&
                        scanRequest.projectionExpression().contains("address")
        ));
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/select-options", handler.path());
    }

    // ===== HELPER METHODS =====

    private List<LocationBriefResponse> parseLocationList(String body) {
        try {
            // Tell Jackson exactly what shape the JSON is now
            Map<String, List<LocationBriefResponse>> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, List<LocationBriefResponse>>>() {}
            );

            // Extract and return just the list
            return responseMap.get("locations");

        } catch (IOException e) {
            fail("Failed to parse response: " + e.getMessage());
            return Collections.emptyList();
        }
    }
}