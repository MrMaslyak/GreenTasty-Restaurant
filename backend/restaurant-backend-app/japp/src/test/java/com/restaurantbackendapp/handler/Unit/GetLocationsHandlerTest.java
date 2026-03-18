package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.locations.GetLocationsHandler;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.service.LocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class GetLocationsHandlerTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private GetLocationsHandler handler;
    private ObjectMapper objectMapper;

    private static final String TABLE_PREFIX = "test-prefix";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        objectMapper = new ObjectMapper();

        LocationRepository locationRepository = new LocationRepository(dynamoDB, TABLE_PREFIX);
        LocationService locationService = new LocationService(locationRepository);
        handler = new GetLocationsHandler(objectMapper, locationService);
    }

    private static Map<String, AttributeValue> createLocationItem(
            String id,
            String address,
            String description,
            Integer totalCapacity,
            Double averageOccupancy,
            String imageUrl,
            Double rating
    ) {
        return Map.ofEntries(
                Map.entry("locationId", AttributeValue.builder().s(id).build()),
                Map.entry("address", AttributeValue.builder().s(address).build()),
                Map.entry("description", AttributeValue.builder().s(description).build()),
                Map.entry("totalCapacity", AttributeValue.builder().n(totalCapacity.toString()).build()),
                Map.entry("averageOccupancy", AttributeValue.builder().n(averageOccupancy.toString()).build()),
                Map.entry("imageUrl", AttributeValue.builder().s(imageUrl).build()),
                Map.entry("rating", AttributeValue.builder().n(rating.toString()).build())
        );
    }

    private List<LocationResponse> parseLocationsResponse(String body) {
        try {
            // Tell Jackson to expect a map containing the "locations" list
            Map<String, List<LocationResponse>> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, List<LocationResponse>>>() {}
            );

            // Extract and return just the list
            return responseMap.get("locations");

        } catch (Exception e) {
            fail("Failed to parse locations response: " + e.getMessage());
            return Collections.emptyList(); // Prevents NullPointerExceptions in your assertions
        }
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn200WithLocationsWhenDatabaseHasLocations() throws JacksonException {
        List<Map<String, AttributeValue>> items = Arrays.asList(
                createLocationItem("loc-1", "123 Main St", "Downtown location", 50, 75.5, "http://image1.jpg", 4.5),
                createLocationItem("loc-2", "456 Oak Ave", "Uptown location", 100, 60.0, "http://image2.jpg", 4.8)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("loc-1"));
        assertTrue(response.getBody().contains("loc-2"));

        // Check if correctly maps to 2 objects
        List<LocationResponse> locations = parseLocationsResponse(response.getBody());

        assertEquals(2, locations.size());
    }

    @Test
    void shouldReturn200WithSingleLocationWhenDatabaseHasSingleLocation() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                createLocationItem("loc-1", "123 Main St", "Downtown location", 50, 75.5, "http://image1.jpg", 4.5)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("loc-1"));
    }

    @Test
    void shouldParseAllFieldsCorrectly() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                createLocationItem("loc-1", "123 Main St", "Test description", 50, 75.5, "http://image.jpg", 4.5)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        String body = response.getBody();
        assertTrue(body.contains("\"id\":\"loc-1\""));
        assertTrue(body.contains("\"address\":\"123 Main St\""));
        assertTrue(body.contains("\"description\":\"Test description\""));
        assertTrue(body.contains("\"totalCapacity\":50"));
        assertTrue(body.contains("\"averageOccupancy\":75.5"));
        assertTrue(body.contains("\"imageUrl\":\"http://mocked-url/image.jpg\""));
        assertTrue(body.contains("\"rating\":4.5"));
    }

    @Test
    void shouldReturnEmptyArrayWhenDatabaseHasNoLocations() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
    }

    @Test
    void shouldHandleLocationsWithMissingOptionalFields() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                Map.ofEntries(
                        Map.entry("locationId", AttributeValue.builder().s("loc-1").build()),
                        Map.entry("address", AttributeValue.builder().s("123 Main Str").build())
                )
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("loc-1"));
    }

    @Test
    void shouldHaveCorsHeadersInSuccessResponse() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                createLocationItem("loc-1", "123 Main St", "Downtown location", 50, 75.5, "http://image1.jpg", 4.5)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    void shouldReturn400WhenDynamoDbThrowsException() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
    }

    @Test
    void shouldReturn400WhenDynamoDbThrowsRuntimeException() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new IllegalStateException("Unexpected state"));

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
    }

    // ==== CORS ====
    @Test
    void shouldHaveCorsHeadersInErrorResponse() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
    }

}
