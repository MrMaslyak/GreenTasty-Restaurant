package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.S3Service;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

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
class GetSpecialityDishesHandlerIntegrationTest {
    // AWS Config
    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static GetSpecialityDishesHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;
    private static S3Service s3Service;

    // Test location and dish IDs
    private static final String TEST_PREFIX = "loc-speciality-test";
    private String locationId1;
    private String locationId2;
    private String dishId1;
    private String dishId2;
    private String dishId3;
    private String dishId4;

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
            s3Service = new S3Service(
                    S3Presigner.builder()
                            .region(region)
                            .credentialsProvider(credentialsProvider)
                            .build(),
                    dotenv.get("S3_BUCKET_IMAGE_NAME", "tm5-team-5-images-bucket-dev"));
            handler = new GetSpecialityDishesHandler(tablePrefix, objectMapper, dynamoDB, s3Service);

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
    void insertTestData() {
        try {
            // Clean up any existing test data first
            deleteAllTestData();

            // Insert test locations
            locationId1 = TEST_PREFIX + "-loc-1";
            locationId2 = TEST_PREFIX + "-loc-2";
            insertLocation(locationId1, "123 Gourmet Street, Paris, France");
            insertLocation(locationId2, "456 Chef Avenue, New York, USA");

            // Insert speciality dishes for location 1
            dishId1 = "dish-sp-" + UUID.randomUUID().toString().substring(0, 8);
            insertDish(dishId1, locationId1, "Lobster Thermidor", "68.50", "450", "dishes/lobster.jpg", true);

            dishId2 = "dish-sp-" + UUID.randomUUID().toString().substring(0, 8);
            insertDish(dishId2, locationId1, "Truffle Risotto", "52.00", "380", "dishes/risotto.jpg", true);

            // Insert speciality dishes for location 2
            dishId3 = "dish-sp-" + UUID.randomUUID().toString().substring(0, 8);
            insertDish(dishId3, locationId2, "Kobe Beef Steak", "95.00", "320", "dishes/kobe.jpg", true);

            // Insert non-speciality dish (should not be returned)
            dishId4 = "dish-reg-" + UUID.randomUUID().toString().substring(0, 8);
            insertDish(dishId4, locationId1, "Regular Pasta", "18.00", "400", "dishes/pasta.jpg", false);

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
            deleteAllTestData();
            System.out.println("Test data cleaned up successfully");
        } catch (Exception e) {
            System.out.println("Failed to cleanup test data: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ===== SUCCESS CASES =====

    @Test
    @Order(1)
    @DisplayName("Should return 200 with speciality dishes when location exists and has specialities")
    void shouldReturnSpecialityDishesForLocation1() throws Exception {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId1));

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));

        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(2, dishes.length, "Should return 2 speciality dishes for location1");

        // Verify all returned dishes are specialities
        for (DishResponse dish : dishes) {
            assertNotNull(dish.id());
            assertNotNull(dish.name());
            assertNotNull(dish.price());
            assertNotNull(dish.weight());
            assertNotNull(dish.imageUrl());
            // Should only have speciality dishes
            assertTrue(dish.id().contains("sp") || dish.name().contains("Lobster") || dish.name().contains("Truffle"),
                    "Returned dish should be a speciality dish");
        }

        System.out.println("Test passed: Retrieved 2 speciality dishes for location 1");
    }

    @Test
    @Order(2)
    @DisplayName("Should return speciality dishes for different location")
    void shouldReturnSpecialityDishesForLocation2() throws Exception {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId2));

        // Assert
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(1, dishes.length, "Should return 1 speciality dish for location2");
        assertEquals("Kobe Beef Steak", dishes[0].name());
        assertEquals(95.0, dishes[0].price());

        System.out.println("Test passed: Retrieved 1 speciality dish for location 2");
    }

    @Test
    @Order(3)
    @DisplayName("Should exclude non-speciality dishes from results")
    void shouldExcludeNonSpecialityDishes() throws Exception {
        // Arrange - location1 has 2 speciality dishes + 1 regular dish
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId1));

        // Assert
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(2, dishes.length, "Should only return speciality dishes, not regular ones");

        // Verify none of the returned dishes are the regular pasta
        for (DishResponse dish : dishes) {
            assertNotEquals("Regular Pasta", dish.name(), "Regular Pasta should not be in results");
        }

        System.out.println("Test passed: Non-speciality dishes correctly excluded");
    }

    @Test
    @Order(4)
    @DisplayName("Should correctly map all dish attributes from DynamoDB")
    void shouldCorrectlyMapDishAttributes() throws Exception {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId1));

        // Assert
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);

        // Verify all attributes are properly mapped
        for (DishResponse dish : dishes) {
            assertNotNull(dish.id(), "Dish ID should not be null");
            assertFalse(dish.id().isEmpty(), "Dish ID should not be empty");

            assertNotNull(dish.name(), "Dish name should not be null");
            assertFalse(dish.name().isEmpty(), "Dish name should not be empty");

            assertNotNull(dish.price(), "Dish price should not be null");
            assertTrue(dish.price() > 0, "Dish price should be positive");

            assertNotNull(dish.weight(), "Dish weight should not be null");
            assertTrue(dish.weight() > 0, "Dish weight should be positive");

            assertNotNull(dish.imageUrl(), "Image URL should not be null");
        }

        System.out.println("Test passed: All attributes correctly mapped");
    }

    // ===== EDGE CASES =====

    @Test
    @Order(5)
    @DisplayName("Should return empty array when location exists but has no speciality dishes")
    void shouldReturnEmptyArrayWhenNoSpecialityDishes() throws Exception {
        // Arrange - create a location with only regular (non-speciality) dishes
        String emptySpecialityLocation = TEST_PREFIX + "-empty-" + UUID.randomUUID().toString().substring(0, 8);
        insertLocation(emptySpecialityLocation, "No Specialities Street");
        String regularDishId = "regular-" + UUID.randomUUID().toString().substring(0, 8);
        insertDish(regularDishId, emptySpecialityLocation, "Regular Burger", "12.00", "300", "dishes/burger.jpg", false);

        try {
            APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

            // Act
            APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", emptySpecialityLocation));

            // Assert
            assertEquals(200, response.getStatusCode());
            DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
            assertEquals(0, dishes.length, "Should return empty array when no speciality dishes");

            System.out.println("Test passed: Empty array returned when no speciality dishes");
        } finally {
            // Cleanup
            deleteLocation(emptySpecialityLocation);
            deleteDish(regularDishId);
        }
    }

    @Test
    @Order(6)
    @DisplayName("Should return 404 when location does not exist")
    void shouldReturn404WhenLocationDoesNotExist() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", "non-existent-location"));

        // Assert
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));

        System.out.println("Test passed: 404 returned for non-existent location");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(7)
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() throws Exception {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId1));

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
    @Order(8)
    @DisplayName("Should return valid JSON array format")
    void shouldReturnValidJsonArray() throws Exception {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", locationId1));

        // Assert
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().startsWith("["), "Response should be a JSON array");
        assertTrue(response.getBody().endsWith("]"), "Response should be a JSON array");

        // Verify it can be parsed as valid JSON
        assertDoesNotThrow(() -> objectMapper.readValue(response.getBody(), DishResponse[].class));

        System.out.println("Test passed: Valid JSON array returned");
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @Order(9)
    @DisplayName("Handler should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @Order(10)
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/{id}/speciality-dishes", handler.path());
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
        }
    }

    private void insertDish(String dishId, String locationId, String name, String price, String weight, String dishUrl, boolean isSpecial) {
        try {
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("dishId", AttributeValue.builder().s(dishId).build());
            item.put("locationId", AttributeValue.builder().s(locationId).build());
            item.put("name", AttributeValue.builder().s(name).build());
            item.put("price", AttributeValue.builder().n(price).build());
            item.put("weight", AttributeValue.builder().n(weight).build());
            item.put("dishUrl", AttributeValue.builder().s(dishUrl).build());
            item.put("isSpecial", AttributeValue.builder().bool(isSpecial).build());
            item.put("category", AttributeValue.builder().s("MAIN_COURSE").build());
            item.put("isAvailable", AttributeValue.builder().bool(true).build());
            item.put("createdAt", AttributeValue.builder().s(System.currentTimeMillis() + "").build());

            PutItemRequest putItemRequest = PutItemRequest.builder()
                    .tableName(tablePrefix + "-MenuItems")
                    .item(item)
                    .build();

            dynamoDB.putItem(putItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to insert dish: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private void deleteDish(String dishId) {
        try {
            DeleteItemRequest deleteItemRequest = DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-MenuItems")
                    .key(Map.of("dishId", AttributeValue.builder().s(dishId).build()))
                    .build();

            dynamoDB.deleteItem(deleteItemRequest);
        } catch (Exception e) {
            System.out.println("Failed to delete dish: " + e.getMessage());
        }
    }

    private void deleteAllTestData() {
        try {
            // Delete by IDs if they exist
            if (dishId1 != null) deleteDish(dishId1);
            if (dishId2 != null) deleteDish(dishId2);
            if (dishId3 != null) deleteDish(dishId3);
            if (dishId4 != null) deleteDish(dishId4);
            if (locationId1 != null) deleteLocation(locationId1);
            if (locationId2 != null) deleteLocation(locationId2);

            // Scan and delete any leftover test data
            scanAndDeleteTestLocations();
            scanAndDeleteTestDishes();
        } catch (Exception e) {
            System.out.println("Warning: Failed to delete all test data: " + e.getMessage());
        }
    }

    private void scanAndDeleteTestLocations() {
        try {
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
                deleteLocation(locId);
            }
        } catch (Exception e) {
            System.out.println("Warning: Failed to scan and delete test locations: " + e.getMessage());
        }
    }

    private void scanAndDeleteTestDishes() {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(tablePrefix + "-MenuItems")
                    .filterExpression("begins_with(dishId, :prefix1) OR begins_with(dishId, :prefix2)")
                    .expressionAttributeValues(Map.of(
                            ":prefix1", AttributeValue.builder().s("dish-sp-").build(),
                            ":prefix2", AttributeValue.builder().s("regular-").build()
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);
            for (var item : scanResponse.items()) {
                String dishId = item.get("dishId").s();
                deleteDish(dishId);
            }
        } catch (Exception e) {
            System.out.println("Warning: Failed to scan and delete test dishes: " + e.getMessage());
        }
    }
}

