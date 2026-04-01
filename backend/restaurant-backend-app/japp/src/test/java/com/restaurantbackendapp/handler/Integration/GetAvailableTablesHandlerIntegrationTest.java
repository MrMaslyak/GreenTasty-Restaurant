package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.tables.GetAvailableTablesHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;
import com.restaurantbackendapp.service.TableService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GetAvailableTablesHandlerIntegrationTest {

    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static GetAvailableTablesHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    private static final String TABLES_TABLE_NAME = "Tables";
    private static final String LOCATIONS_TABLE_NAME = "Locations";
    private static final String RESERVATIONS_TABLE_NAME = "Reservations";

    private static final String TEST_ID_PREFIX = "integ-avail-";
    private static final LocalDate BASE_TEST_DATE = LocalDate.now().plusDays(21);

    private static final Map<String, String> createdLocations = new HashMap<>();
    private static final Map<String, String> createdTables = new HashMap<>();
    private static final Map<String, String> createdReservations = new HashMap<>();
    @BeforeAll
    static void setUp() {
        try {
            Dotenv dotenv = Dotenv.configure()
                    .directory("../")
                    .filename("test.env")
                    .ignoreIfMissing()
                    .load();

            tablePrefix = getFromDotenvOrEnv(dotenv, "TABLE_PREFIX");

            AwsCredentialsProvider credentialsProvider = AwsTestCredentialsProvider.create(dotenv);
            Region region = getRegionFromEnvOrDefault(dotenv);

            dynamoDB = DynamoDbClient.builder()
                    .region(region)
                    .credentialsProvider(credentialsProvider)
                    .build();

            String imageBucketName = getFromDotenvOrEnv(dotenv, "S3_BUCKET_IMAGE_NAME");

            if (imageBucketName == null || imageBucketName.isBlank())
                throw new RuntimeException("S3_BUCKET_IMAGE_NAME var not set");

            objectMapper = new ObjectMapper();

            // 1. Initialize the repositories
            var tableRepository = new TableRepository(dynamoDB, tablePrefix);
            var reservationRepository = new ReservationRepository(tablePrefix, dynamoDB);
            var locationRepository = new LocationRepository(dynamoDB, tablePrefix);

            // 2. Initialize the service
            var tableService = new TableService(tableRepository, locationRepository, reservationRepository);

            // 3. Initialize the handler using the correct constructor
            handler = new GetAvailableTablesHandler(objectMapper, tableService);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);
        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @BeforeEach
    void beforeEach() {
        cleanupCreatedItems();
    }

    @AfterAll
    static void tearDown() {
        cleanupCreatedItems();
    }

    private TableResponse[] parseTablesResponse(String body) {
        try {
            // Map the wrapper object {"tables": [...]}
            Map<String, TableResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, TableResponse[]>>() {}
            );

            return responseMap.get("tables");

        } catch (Exception e) {
            fail("Failed to parse tables response: " + e.getMessage());
            return new TableResponse[0]; // Prevents NullPointerExceptions later in the test
        }
    }

    @Test
    void shouldReturnAvailableTablesForFutureDateTimeAndExcludeBookedOnes() throws Exception {
        String locationId = createLocation();
        String table1 = createTable(locationId, 101, 4);
        String table2 = createTable(locationId, 102, 4);

        String date = BASE_TEST_DATE.toString();
        createReservation(table1, locationId, date + "T12:30:00Z", date + "T13:30:00Z");

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", locationId,
                "date", date,
                "time", "12:00"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));

        TableResponse[] body = parseTablesResponse(response.getBody());
        assertEquals(1, body.length);
        assertEquals(table2, body[0].tableId());
        assertEquals(locationId, body[0].locationId());
    }

    @Test
    void shouldFilterByDateOnlyForEntireWorkingDay() throws Exception {
        String locationId = createLocation();
        String table1 = createTable(locationId, 201, 4);
        String table2 = createTable(locationId, 202, 4);

        String date = BASE_TEST_DATE.plusDays(1).toString();
        createReservation(table1, locationId, date + "T20:00:00Z", date + "T21:30:00Z");

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", locationId,
                "date", date
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        TableResponse[] body = parseTablesResponse(response.getBody());
        assertEquals(1, body.length);
        assertEquals(table2, body[0].tableId());
    }

    @Test
    void shouldFilterByTimeOnlyWithinOneMonthWindow() throws Exception {
        String locationId = createLocation();
        String table1 = createTable(locationId, 301, 4);
        String table2 = createTable(locationId, 302, 4);

        String inRangeDate = LocalDate.now().plusDays(7).toString();
        String outOfRangeDate = LocalDate.now().plusDays(45).toString();

        createReservation(table1, locationId, inRangeDate + "T12:00:00Z", inRangeDate + "T13:30:00Z");
        createReservation(table2, locationId, outOfRangeDate + "T12:00:00Z", outOfRangeDate + "T13:30:00Z");

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", locationId,
                "time", "12:00"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        TableResponse[] body = parseTablesResponse(response.getBody());
        assertEquals(1, body.length);
        assertEquals(table2, body[0].tableId());
    }

    @Test
    void shouldReturnAllTablesWhenNoDateAndNoTime() throws Exception {
        String locationId = createLocation();
        String table1 = createTable(locationId, 401, 2);
        String table2 = createTable(locationId, 402, 6);

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", locationId,
                "guests", "2"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(200, response.getStatusCode());
        TableResponse[] body = parseTablesResponse(response.getBody());
        assertEquals(2, body.length);

        Set<String> returnedIds = Arrays.stream(body)
                .map(TableResponse::tableId)
                .collect(Collectors.toSet());
        assertTrue(returnedIds.contains(table1));
        assertTrue(returnedIds.contains(table2));
        assertNotNull(body[0].availableSlots());
    }

    @Test
    void shouldReturn404WhenLocationDoesNotExist() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", TEST_ID_PREFIX + "missing-" + UUID.randomUUID()
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("not found"));
    }

    private static String createLocation() {
        String locationId = TEST_ID_PREFIX + "loc-" + UUID.randomUUID();

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("address", DynamoDbMapper.str("Integration Street 1"));
        item.put("description", DynamoDbMapper.str("Integration test location"));
        item.put("totalCapacity", DynamoDbMapper.num("20"));
        item.put("averageOccupancy", DynamoDbMapper.num("0.5"));
        item.put("imageUrl", DynamoDbMapper.str("locations/test.jpg"));
        item.put("rating", DynamoDbMapper.num("4.5"));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + LOCATIONS_TABLE_NAME)
                .item(item)
                .build());

        createdLocations.put(locationId, locationId);
        return locationId;
    }

    private static String createTable(String locationId, int tableNumber, int capacity) {
        String tableId = TEST_ID_PREFIX + "tbl-" + UUID.randomUUID();

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("tableId", DynamoDbMapper.str(tableId));
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("tableNumber", DynamoDbMapper.num(Integer.toString(tableNumber)));
        item.put("capacity", DynamoDbMapper.num(Integer.toString(capacity)));
        item.put("waiterId", DynamoDbMapper.str("waiter@example.com"));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + TABLES_TABLE_NAME)
                .item(item)
                .build());

        createdTables.put(tableId, tableId);
        return tableId;
    }

    private static void createReservation(String tableId,
                                          String locationId,
                                          String startTime,
                                          String endTime) {
        String reservationId = TEST_ID_PREFIX + "res-" + UUID.randomUUID();

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", DynamoDbMapper.str(reservationId));
        item.put("customerId", DynamoDbMapper.str("john@example.com"));
        item.put("waiterId", DynamoDbMapper.str("waiter@example.com"));
        item.put("tableId", DynamoDbMapper.str(tableId));
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("guestsCount", DynamoDbMapper.num("2"));
        item.put("startTime", DynamoDbMapper.str(startTime));
        item.put("endTime", DynamoDbMapper.str(endTime));
        item.put("status", DynamoDbMapper.str("Reserved"));
        item.put("isAnonymous", DynamoDbMapper.bool(false));
        item.put("createdBy", DynamoDbMapper.str("Integration"));
        item.put("createdAt", DynamoDbMapper.str(DynamoDbMapper.now()));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                .item(item)
                .build());

        createdReservations.put(reservationId, reservationId);
    }

    private static void cleanupCreatedItems() {
        createdReservations.keySet().forEach(GetAvailableTablesHandlerIntegrationTest::deleteReservation);
        createdTables.keySet().forEach(GetAvailableTablesHandlerIntegrationTest::deleteTable);
        createdLocations.keySet().forEach(GetAvailableTablesHandlerIntegrationTest::deleteLocation);

        createdReservations.clear();
        createdTables.clear();
        createdLocations.clear();
    }

    private static void deleteReservation(String reservationId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                    .key(Map.of("reservationId", DynamoDbMapper.str(reservationId)))
                    .build());
        } catch (Exception ignored) {
        }
    }

    private static void deleteTable(String tableId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + TABLES_TABLE_NAME)
                    .key(Map.of("tableId", DynamoDbMapper.str(tableId)))
                    .build());
        } catch (Exception ignored) {
        }
    }

    private static void deleteLocation(String locationId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + LOCATIONS_TABLE_NAME)
                    .key(Map.of("locationId", DynamoDbMapper.str(locationId)))
                    .build());
        } catch (Exception ignored) {
        }
    }
}
