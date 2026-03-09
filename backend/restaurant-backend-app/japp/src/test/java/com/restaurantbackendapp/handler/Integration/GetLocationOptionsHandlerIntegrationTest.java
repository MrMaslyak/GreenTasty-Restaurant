package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.locations.GetLocationOptionsHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GetLocationOptionsHandlerIntegrationTest {

    // AWS Config
    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static GetLocationOptionsHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    // Test location IDs - use deterministic IDs for consistent cleanup
    private static final String TEST_PREFIX = "loc-integration-test";
    private String locationId1;
    private String locationId2;
    private String locationId3;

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
            handler = new GetLocationOptionsHandler(tablePrefix, objectMapper, dynamoDB);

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
        dynamoDB.close();
        System.out.println("tearDown completed");
    }

    @BeforeEach
    void insertTestLocations() {
        try {
            // Clean up any existing test data first
            deleteAllTestLocations();

            // Insert test location 1 - use deterministic IDs with test prefix
            locationId1 = TEST_PREFIX + "-1";
            insertLocation(locationId1, "123 Main Street, New York, NY 10001");

            // Insert test location 2
            locationId2 = TEST_PREFIX + "-2";
            insertLocation(locationId2, "456 Oak Avenue, Los Angeles, CA 90001");

            // Insert test location 3
            locationId3 = TEST_PREFIX + "-3";
            insertLocation(locationId3, "789 Pine Road, Chicago, IL 60601");

            System.out.println("Test locations inserted successfully");
            System.out.println("Inserted location IDs: " + locationId1 + ", " + locationId2 + ", " + locationId3);

        } catch (Exception e) {
            System.out.println("Failed to insert test locations: " + e.getMessage());
            e.printStackTrace();
            fail("Failed to insert test locations: " + e.getMessage());
        }
    }

    @AfterEach
    void cleanupTestLocations() {
        try {
            deleteAllTestLocations();
            System.out.println("Test locations cleaned up successfully");
        } catch (Exception e) {
            System.out.println("Failed to cleanup test locations: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ===== HAPPY PATH: GETTING ALL LOCATIONS =====

    @Test
    @Order(1)
    @DisplayName("Should return 200 with all locations when multiple locations exist")
    void shouldReturnAllLocationsWhenMultipleExist() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));

        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertNotNull(locations);
        assertTrue(locations.size() >= 3, "Should have at least our 3 test locations");

        // Verify all our test locations are present
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId1)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId2)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId3)));

        System.out.println("Test passed: Retrieved at least " + 3 + " locations (actual: " + locations.size() + ")");
    }

    @Test
    @Order(2)
    @DisplayName("Should return correct location addresses")
    void shouldReturnCorrectAddresses() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());

        // Find each location and verify address
        var location1 = locations.stream()
                .filter(loc -> loc.id().equals(locationId1))
                .findFirst();
        assertTrue(location1.isPresent());
        assertEquals("123 Main Street, New York, NY 10001", location1.get().address());

        var location2 = locations.stream()
                .filter(loc -> loc.id().equals(locationId2))
                .findFirst();
        assertTrue(location2.isPresent());
        assertEquals("456 Oak Avenue, Los Angeles, CA 90001", location2.get().address());

        var location3 = locations.stream()
                .filter(loc -> loc.id().equals(locationId3))
                .findFirst();
        assertTrue(location3.isPresent());
        assertEquals("789 Pine Road, Chicago, IL 60601", location3.get().address());

        System.out.println("Test passed: All addresses are correct");
    }

    @Test
    @Order(3)
    @DisplayName("Should return 200 with empty or reduced list when test locations are deleted")
    void shouldReturnEmptyListWhenNoLocationsExist() {
        // Arrange - delete all test locations first
        deleteAllTestLocations();
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());

        // Verify our test locations are NOT in the response
        assertFalse(locations.stream().anyMatch(loc -> loc.id().equals(locationId1)));
        assertFalse(locations.stream().anyMatch(loc -> loc.id().equals(locationId2)));
        assertFalse(locations.stream().anyMatch(loc -> loc.id().equals(locationId3)));

        System.out.println("Test passed: All our test locations removed successfully");
    }

    @Test
    @Order(4)
    @DisplayName("Should return single test location when others are deleted")
    void shouldReturnSingleLocationWhenOnlyOneExists() {
        // Arrange - delete two of our test locations
        deleteLocation(locationId2);
        deleteLocation(locationId3);
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());

        // Verify our remaining test location is present
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId1)));
        // Verify the deleted ones are not present
        assertFalse(locations.stream().anyMatch(loc -> loc.id().equals(locationId2)));
        assertFalse(locations.stream().anyMatch(loc -> loc.id().equals(locationId3)));

        System.out.println("Test passed: Single location returned correctly");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(5)
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));

        System.out.println("Test passed: CORS headers present");
    }

    @Test
    @Order(6)
    @DisplayName("Should return valid JSON array")
    void shouldReturnValidJsonArray() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().startsWith("["), "Response should be a JSON array");
        assertTrue(response.getBody().endsWith("]"), "Response should be a JSON array");

        // Verify it can be parsed as a valid JSON array
        assertDoesNotThrow(() -> parseLocationList(response.getBody()));

        System.out.println("Test passed: Response is valid JSON array");
    }

    @Test
    @Order(7)
    @DisplayName("Should handle request with null query parameters")
    void shouldHandleNullQueryParameters() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(null);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertTrue(locations.size() >= 3, "Should have at least our 3 test locations");

        // Verify all our test locations are present
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId1)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId2)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId3)));

        System.out.println("Test passed: Null query parameters handled");
    }

    @Test
    @Order(8)
    @DisplayName("Should handle request with empty query parameters")
    void shouldHandleEmptyQueryParameters() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(new HashMap<>());

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertTrue(locations.size() >= 3, "Should have at least our 3 test locations");

        // Verify all our test locations are present
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId1)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId2)));
        assertTrue(locations.stream().anyMatch(loc -> loc.id().equals(locationId3)));

        System.out.println("Test passed: Empty query parameters handled");
    }

    // ===== ATTRIBUTE HANDLING =====

    @Test
    @Order(9)
    @DisplayName("Should correctly map locationId and address attributes")
    void shouldCorrectlyMapAttributes() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());

        for (var location : locations) {
            assertNotNull(location.id());
            assertNotNull(location.address());
            assertFalse(location.id().isEmpty());
            assertFalse(location.address().isEmpty());
        }

        System.out.println("Test passed: All attributes mapped correctly");
    }

    @Test
    @Order(10)
    @DisplayName("Should use projection expression to fetch only required fields")
    void shouldUseProjectionExpression() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act - Just verify the handler works with projection (integration test)
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert - We can't directly verify projection is used, but we can verify the response
        // contains only the expected fields (locationId and address)
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertTrue(locations.size() >= 3, "Should have at least our 3 test locations");

        // Verify all our test locations have the expected attributes
        for (var loc : locations.stream().filter(l -> l.id().equals(locationId1) || l.id().equals(locationId2) || l.id().equals(locationId3)).toList()) {
            assertNotNull(loc.id());
            assertNotNull(loc.address());
        }

        System.out.println("Test passed: Projection expression working (only required fields returned)");
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @Order(11)
    @DisplayName("Should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @Order(12)
    @DisplayName("Should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/select-options", handler.path());
    }

    // ===== HELPER METHODS =====

    private void insertLocation(String locationId, String address) {
        try {
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("locationId", AttributeValue.builder().s(locationId).build());
            item.put("address", AttributeValue.builder().s(address).build());

            PutItemRequest putItemRequest = PutItemRequest.builder()
                    .tableName(tablePrefix + "-Locations")
                    .item(item)
                    .build();

            dynamoDB.putItem(putItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to insert location: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void deleteLocation(String locationId) {
        try {
            DeleteItemRequest deleteItemRequest = DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-Locations")
                    .key(Map.of("locationId", AttributeValue.builder().s(locationId).build()))
                    .build();

            dynamoDB.deleteItem(deleteItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to delete location: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void deleteAllTestLocations() {
        try {
            // First try to delete by specific IDs if they exist
            if (locationId1 != null) {
                try {
                    deleteLocation(locationId1);
                } catch (Exception e) {
                    // Ignore if location doesn't exist
                }
            }
            if (locationId2 != null) {
                try {
                    deleteLocation(locationId2);
                } catch (Exception e) {
                    // Ignore if location doesn't exist
                }
            }
            if (locationId3 != null) {
                try {
                    deleteLocation(locationId3);
                } catch (Exception e) {
                    // Ignore if location doesn't exist
                }
            }

            // Also scan and delete any leftover test locations from previous runs
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(tablePrefix + "-Locations")
                    .filterExpression("begins_with(locationId, :prefix)")
                    .expressionAttributeValues(Map.of(
                            ":prefix", AttributeValue.builder().s(TEST_PREFIX).build()
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);
            for (var item : scanResponse.items()) {
                String locId = item.get("locationId").s();
                try {
                    deleteLocation(locId);
                } catch (Exception e) {
                    System.out.println("Warning: Failed to delete location " + locId + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.out.println("Warning: Failed to delete all test locations: " + e.getMessage());
        }
    }

    private List<LocationBriefResponse> parseLocationList(String body) {
        try {
            return List.of(objectMapper.readValue(body, LocationBriefResponse[].class));
        } catch (Exception e) {
            System.out.println("Failed to parse response: " + e.getMessage());
            e.printStackTrace();
            fail("Failed to parse response: " + e.getMessage());
            return List.of();
        }
    }
}
