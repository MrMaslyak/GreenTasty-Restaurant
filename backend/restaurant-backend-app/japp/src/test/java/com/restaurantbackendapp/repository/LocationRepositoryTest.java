package com.restaurantbackendapp.repository;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.model.response.LocationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocationRepository Tests")
public class LocationRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private LambdaLogger logger;

    private LocationRepository locationRepository;
    private static final String TABLE_PREFIX = "test-prefix";

    @BeforeEach
    void setUp() {
        locationRepository = new LocationRepository(dynamoDB, TABLE_PREFIX);
    }

    @Test
    void shouldReturnMultipleLocationsWhenDatabaseHasLocations() {
        List<Map<String, AttributeValue>> items = Arrays.asList(
                createLocationItem("loc-1", "123 Main St", "Downtown location", 50, 75.5, "http://image1.jpg", 4.5),
                createLocationItem("loc-2", "456 Oak Ave", "Uptown location", 100, 60.0, "http://image2.jpg", 4.8)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        List<LocationResponse> locations = locationRepository.getAllLocations();

        assertEquals(2, locations.size());
        assertEquals("loc-1", locations.get(0).id());
        assertEquals("loc-2", locations.get(1).id());
    }

    @Test
    void shouldReturnSingleLocationWhenDatabaseHasSingleLocation() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                createLocationItem("loc-1", "123 Main St", "Downtown location", 50, 75.5, "http://image1.jpg", 4.5)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        List<LocationResponse> locations = locationRepository.getAllLocations();

        assertEquals(1, locations.size());
        assertEquals("loc-1", locations.get(0).id());
    }

    @Test
    void shouldParseAllFieldsCorrectly() {
        List<Map<String, AttributeValue>> items = Collections.singletonList(
                createLocationItem("loc-1", "123 Main St", "Test description", 50, 75.5, "http://image.jpg", 4.5)
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        List<LocationResponse> locations = locationRepository.getAllLocations();
        LocationResponse loc = locations.get(0);

        assertEquals("loc-1", loc.id());
        assertEquals("123 Main St", loc.address());
        assertEquals("Test description", loc.description());
        assertEquals(50, loc.totalCapacity());
        assertEquals(75.5, loc.averageOccupancy());
        assertEquals("http://image.jpg", loc.imageUrl());
        assertEquals(4.5, loc.rating());
    }

    @Test
    void shouldReturnEmptyListWhenDatabaseHasNoLocations() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

        List<LocationResponse> locations = locationRepository.getAllLocations();

        assertTrue(locations.isEmpty());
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

        List<LocationResponse> locations = locationRepository.getAllLocations();

        assertEquals(1, locations.size());
        assertEquals("loc-1", locations.get(0).id());
        assertEquals("123 Main Str", locations.get(0).address());
    }

    @Test
    void shouldThrowExceptionWhenDynamoDbThrowsException() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        assertThrows(RuntimeException.class, () -> locationRepository.getAllLocations());
    }

    @Test
    void shouldReturnMultipleLocationOptions() {
        Map<String, AttributeValue> location1 = new HashMap<>();
        location1.put("locationId", AttributeValue.builder().s("loc-001").build());
        location1.put("address", AttributeValue.builder().s("123 Main St, NYC").build());

        Map<String, AttributeValue> location2 = new HashMap<>();
        location2.put("locationId", AttributeValue.builder().s("loc-002").build());
        location2.put("address", AttributeValue.builder().s("456 Oak Ave, LA").build());

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Arrays.asList(location1, location2))
                .build();

        when(dynamoDB.scan((ScanRequest) any(ScanRequest.class))).thenReturn(scanResponse);

        List<LocationBriefResponse> locations = locationRepository.getLocationOptions();

        assertEquals(2, locations.size());
        assertEquals("loc-001", locations.get(0).id());
        assertEquals("123 Main St, NYC", locations.get(0).address());
        assertEquals("loc-002", locations.get(1).id());
    }

    @Test
    void shouldHandleMissingLocationIdInOptions() {
        Map<String, AttributeValue> location = new HashMap<>();
        location.put("address", AttributeValue.builder().s("123 Main St").build());

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(scanResponse);

        List<LocationBriefResponse> locations = locationRepository.getLocationOptions();

        assertEquals(1, locations.size());
        assertEquals("", locations.get(0).id()); // Default empty string
        assertEquals("123 Main St", locations.get(0).address());
    }

    @Test
    void shouldHandleBothAttributesMissingInOptions() {
        Map<String, AttributeValue> location = new HashMap<>();

        ScanResponse scanResponse = ScanResponse.builder()
                .items(Collections.singletonList(location))
                .build();

        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(scanResponse);

        List<LocationBriefResponse> locations = locationRepository.getLocationOptions();

        assertEquals(1, locations.size());
        assertEquals("", locations.get(0).id());
        assertEquals("", locations.get(0).address());
    }

    @Test
    void shouldUseCorrectTableNameForOptions() {
        ScanResponse scanResponse = ScanResponse.builder().items(Collections.emptyList()).build();
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(scanResponse);

        locationRepository.getLocationOptions();

        verify(dynamoDB).scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.tableName().equals(TABLE_PREFIX + "-Locations")
        ));
    }

    @Test
    void shouldUseProjectionExpressionForOptions() {
        ScanResponse scanResponse = ScanResponse.builder().items(Collections.emptyList()).build();
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(scanResponse);

        locationRepository.getLocationOptions();

        verify(dynamoDB).scan((ScanRequest) argThat((ScanRequest scanRequest) ->
                scanRequest.projectionExpression() != null &&
                        scanRequest.projectionExpression().contains("locationId") &&
                        scanRequest.projectionExpression().contains("address")
        ));
    }

    @Test
    void shouldReturnFalseWhenLocationDoesNotExist() {
        // No item means hasItem() returns false
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        boolean exists = locationRepository.locationExists("non-existent", logger);

        assertFalse(exists);
        verify(dynamoDB, times(1)).getItem(any(GetItemRequest.class));
    }

    @Test
    void shouldReturnFalseAndLogWhenLocationLookupFails() {
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenThrow(new RuntimeException("Database connection failed"));

        boolean exists = locationRepository.locationExists("loc-123", logger);

        assertFalse(exists);
        verify(logger).log(contains("ERROR getting location"));
    }

    @Test
    @DisplayName("Should return true when location exists in the database")
    void shouldReturnTrueWhenLocationExists() {
        GetItemResponse response = GetItemResponse.builder()
                .item(Map.of("locationId", AttributeValue.builder().s("loc-123").build()))
                .build();

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(response);

        boolean exists = locationRepository.locationExists("loc-123", logger);

        assertTrue(exists);
        verify(dynamoDB, times(1)).getItem(any(GetItemRequest.class));
    }

    @Test
    @DisplayName("Should return LocationResponse when location ID exists")
    void shouldReturnLocationWhenIdExists() {
        Map<String, AttributeValue> item = createLocationItem(
                "loc-1", "123 Main St", "Downtown", 50, 75.5, "http://image.jpg", 4.5
        );

        GetItemResponse response = GetItemResponse.builder().item(item).build();
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(response);

        LocationResponse result = locationRepository.getLocationById("loc-1");

        assertNotNull(result);
        assertEquals("loc-1", result.id());
        assertEquals("123 Main St", result.address());
    }

    @Test
    @DisplayName("Should return null when location ID does not exist")
    void shouldReturnNullWhenLocationIdDoesNotExist() {
        GetItemResponse response = GetItemResponse.builder().build(); // No item
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(response);

        LocationResponse result = locationRepository.getLocationById("non-existent-id");

        assertNull(result);
    }

    @Test
    @DisplayName("Should return address string when location exists")
    void shouldReturnAddressWhenIdExists() {
        Map<String, AttributeValue> item = Map.of(
                "address", AttributeValue.builder().s("789 Pine St").build()
        );

        GetItemResponse response = GetItemResponse.builder().item(item).build();
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(response);

        String address = locationRepository.getLocationAddressById("loc-123");

        assertEquals("789 Pine St", address);
    }

    @Test
    @DisplayName("Should return empty string when location does not exist for address lookup")
    void shouldReturnEmptyStringWhenLocationAddressDoesNotExist() {
        GetItemResponse response = GetItemResponse.builder().build(); // No item
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(response);

        String address = locationRepository.getLocationAddressById("non-existent-id");

        assertEquals("", address);
    }

    private static Map<String, AttributeValue> createLocationItem(
            String id, String address, String description,
            Integer totalCapacity, Double averageOccupancy,
            String imageUrl, Double rating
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
}
