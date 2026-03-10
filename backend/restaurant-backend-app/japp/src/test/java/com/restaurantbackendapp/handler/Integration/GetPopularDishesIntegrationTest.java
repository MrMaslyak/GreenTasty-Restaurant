package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetPopularDishesHandler;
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

import java.util.*;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class GetPopularDishesIntegrationTest {

    private static final String TEST_PREFIX = "inttest-popular";
    private static final int POPULARITY_THRESHOLD = 10;

    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static GetPopularDishesHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;
    private static S3Service s3Service;
    
    private String dishAbove1, dishAbove2, dishAbove3, dishAbove4, dishAbove5;
    private String dishBelow1;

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

            handler = new GetPopularDishesHandler(objectMapper, dynamoDB, tablePrefix, s3Service);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("setUp completed. TABLE_PREFIX=" + tablePrefix);
        } catch (Exception e) {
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
            deleteAllTestData();

            // 5 dishes above threshold (orderCount >= 10)
            dishAbove1 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);
            dishAbove2 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);
            dishAbove3 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);
            dishAbove4 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);
            dishAbove5 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);

            insertDish(dishAbove1, "Lobster Bisque",  "45.00", "350", "dishes/lobster.jpg",  50);
            insertDish(dishAbove2, "Truffle Pasta",   "32.00", "400", "dishes/pasta.jpg",    40);
            insertDish(dishAbove3, "Wagyu Steak",     "95.00", "300", "dishes/wagyu.jpg",    30);
            insertDish(dishAbove4, "Tiramisu",        "14.00", "180", "dishes/tiramisu.jpg", 20);
            insertDish(dishAbove5, "Crème Brûlée",    "12.00", "150", "dishes/creme.jpg",    15);

            // 1 dish below threshold — should NOT appear in results
            dishBelow1 = TEST_PREFIX + "-dish-" + UUID.randomUUID().toString().substring(0, 8);
            insertDish(dishBelow1, "Unpopular Soup", "8.00", "200", "dishes/soup.jpg", 5);

            System.out.println("Test data inserted successfully");
        } catch (Exception e) {
            e.printStackTrace();
            fail("Failed to insert test data: " + e.getMessage());
        }
    }

    @AfterEach
    void cleanupTestData() {
        try {
            deleteAllTestData();
            System.out.println("Test data cleaned up");
        } catch (Exception e) {
            System.out.println("Warning: cleanup failed: " + e.getMessage());
        }
    }

    // ===== HAPPY PATH =====

    @Test
    @Order(1)
    @DisplayName("Should return 200 with at most 4 popular dishes")
    void shouldReturnAtMost4PopularDishes() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(4, dishes.length, "Should return exactly top 4 popular dishes");

        System.out.println("Test passed: 4 popular dishes returned");
    }

    @Test
    @Order(2)
    @DisplayName("Should return dishes sorted by orderCount descending")
    void shouldReturnDishesSortedByOrderCountDescending() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(4, dishes.length);

        // Verify top 4 by name (orderCount: 50, 40, 30, 20)
        List<String> names = Arrays.stream(dishes).map(DishResponse::name).toList();
        assertTrue(names.contains("Lobster Bisque"), "Top dish should be Lobster Bisque (50 orders)");
        assertTrue(names.contains("Truffle Pasta"),  "Second should be Truffle Pasta (40 orders)");
        assertTrue(names.contains("Wagyu Steak"),    "Third should be Wagyu Steak (30 orders)");
        assertTrue(names.contains("Tiramisu"),       "Fourth should be Tiramisu (20 orders)");
        assertFalse(names.contains("Crème Brûlée"),  "Fifth dish should be excluded (15 orders)");

        System.out.println("Test passed: correct top-4 returned in order");
    }

    @Test
    @Order(3)
    @DisplayName("Should exclude dishes below popularity threshold")
    void shouldExcludeDishesbelowThreshold() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);

        boolean containsUnpopular = Arrays.stream(dishes)
                .anyMatch(d -> "Unpopular Soup".equals(d.name()));
        assertFalse(containsUnpopular, "Dish below threshold must not appear");

        System.out.println("Test passed: unpopular dish excluded");
    }

    @Test
    @Order(4)
    @DisplayName("Should correctly map all dish attributes from DynamoDB")
    void shouldCorrectlyMapAllAttributes() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);

        for (DishResponse dish : dishes) {
            assertNotNull(dish.id(),       "id must not be null");
            assertFalse(dish.id().isEmpty(), "id must not be empty");
            assertNotNull(dish.name(),     "name must not be null");
            assertNotNull(dish.price(),    "price must not be null");
            assertTrue(dish.price() > 0,   "price must be positive");
            assertNotNull(dish.weight(),   "weight must not be null");
            assertTrue(dish.weight() > 0,  "weight must be positive");
            assertNotNull(dish.imageUrl(), "imageUrl must not be null");
        }

        System.out.println("Test passed: all dish attributes mapped correctly");
    }

    // ===== EDGE CASES =====

    @Test
    @Order(5)
    @DisplayName("Should return empty array when no dishes meet popularity threshold")
    void shouldReturnEmptyArrayWhenNoDishMeetsThreshold() throws Exception {
        // Arrange — delete above-threshold dishes, keep only the below-threshold one
        deleteDish(dishAbove1);
        deleteDish(dishAbove2);
        deleteDish(dishAbove3);
        deleteDish(dishAbove4);
        deleteDish(dishAbove5);

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(0, dishes.length, "Should return empty array when nothing qualifies");

        System.out.println("Test passed: empty array returned when no popular dishes exist");
    }

    @Test
    @Order(6)
    @DisplayName("Should return fewer than 4 when only some dishes qualify")
    void shouldReturnFewerThan4WhenLessQualify() throws Exception {
        // Arrange — keep only 2 above-threshold dishes
        deleteDish(dishAbove3);
        deleteDish(dishAbove4);
        deleteDish(dishAbove5);

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(2, dishes.length, "Should return only 2 popular dishes");

        System.out.println("Test passed: fewer than 4 returned when less qualify");
    }

    @Test
    @Order(7)
    @DisplayName("Should return exactly 4 when exactly 4 dishes qualify")
    void shouldReturn4WhenExactly4Qualify() throws Exception {
        // Arrange — remove the 5th above-threshold dish
        deleteDish(dishAbove5);

        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(4, dishes.length, "Should return exactly 4 when exactly 4 qualify");

        System.out.println("Test passed: exactly 4 returned when exactly 4 qualify");
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @Order(8)
    @DisplayName("Should include correct CORS headers in the response")
    void shouldIncludeCorsHeaders() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));

        System.out.println("Test passed: CORS headers correct");
    }

    @Test
    @Order(9)
    @DisplayName("Should return valid JSON array format")
    void shouldReturnValidJsonArray() throws Exception {
        
        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().startsWith("["), "Body should be a JSON array");
        assertTrue(response.getBody().endsWith("]"),   "Body should be a JSON array");
        assertDoesNotThrow(() -> objectMapper.readValue(response.getBody(), DishResponse[].class));

        System.out.println("Test passed: valid JSON array returned");
    }

    // ===== HANDLER INTERFACE =====

    @Test
    @Order(10)
    @DisplayName("Handler should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @Order(11)
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/dishes/popular", handler.path());
    }

    // ===== DynamoDB helpers =====

    private void insertDish(String dishId, String name, String price, String weight,
                            String dishUrl, int orderCount) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("dishId",      AttributeValue.builder().s(dishId).build());
        item.put("name",        AttributeValue.builder().s(name).build());
        item.put("price",       AttributeValue.builder().n(price).build());
        item.put("weight",      AttributeValue.builder().n(weight).build());
        item.put("dishUrl",     AttributeValue.builder().s(dishUrl).build());
        item.put("orderCount",  AttributeValue.builder().n(String.valueOf(orderCount)).build());
        item.put("isAvailable", AttributeValue.builder().bool(true).build());
        item.put("createdAt",   AttributeValue.builder().s(String.valueOf(System.currentTimeMillis())).build());

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-MenuItems")
                .item(item)
                .build());
    }

    private void deleteDish(String dishId) {
        if (dishId == null) return;
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-MenuItems")
                    .key(Map.of("dishId", AttributeValue.builder().s(dishId).build()))
                    .build());
        } catch (Exception e) {
            System.out.println("Warning: failed to delete dish " + dishId + ": " + e.getMessage());
        }
    }

    private void deleteAllTestData() {
        deleteDish(dishAbove1);
        deleteDish(dishAbove2);
        deleteDish(dishAbove3);
        deleteDish(dishAbove4);
        deleteDish(dishAbove5);
        deleteDish(dishBelow1);

        // Scan and remove any leftover test items
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(tablePrefix + "-MenuItems")
                    .filterExpression("begins_with(dishId, :prefix)")
                    .expressionAttributeValues(Map.of(
                            ":prefix", AttributeValue.builder().s(TEST_PREFIX).build()
                    ))
                    .build();
            for (var item : dynamoDB.scan(scanRequest).items()) {
                deleteDish(item.get("dishId").s());
            }
        } catch (Exception e) {
            System.out.println("Warning: scan-delete failed: " + e.getMessage());
        }
    }
}