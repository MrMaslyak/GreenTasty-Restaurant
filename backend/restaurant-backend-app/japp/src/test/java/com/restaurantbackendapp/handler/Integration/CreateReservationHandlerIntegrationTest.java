package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.CreateReservationHandler;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDate;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider.getRegionFromEnvOrDefault;
import static com.restaurantbackendapp.handler.Integration.util.EnvironmentUtil.getFromDotenvOrEnv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreateReservationHandlerIntegrationTest {

    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static CreateReservationHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    private static final String TABLES_TABLE_NAME = "Tables";
    private static final String RESERVATIONS_TABLE_NAME = "Reservations";

    private static final String CUSTOMER_EMAIL = "john@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";

    private static final LocalDate BASE_TEST_DATE = LocalDate.now().plusDays(30);
    private static final String RESERVATION_DATE = BASE_TEST_DATE.toString();
    private static final String CONFLICT_DATE = BASE_TEST_DATE.plusDays(1).toString();
    private static final String BOUNDARY_DATE = BASE_TEST_DATE.plusDays(2).toString();

    private static final Map<String, String> createdReservations = new HashMap<>();
    private static final Map<String, String> createdTables = new HashMap<>();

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

            objectMapper = new ObjectMapper();
            handler = new CreateReservationHandler(tablePrefix, objectMapper, dynamoDB);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("CreateReservationHandlerIntegrationTest setUp completed");
        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace(System.err);
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    @AfterAll
    static void tearDown() {
        createdReservations.values().forEach(CreateReservationHandlerIntegrationTest::deleteReservationFromDynamoDB);
        createdTables.values().forEach(CreateReservationHandlerIntegrationTest::deleteTableFromDynamoDB);
        if (dynamoDB != null) {
            dynamoDB.close();
        }
    }

    // ===== HELPERS =====

    private String buildJwtToken(String email) {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\"}").getBytes());
        return "header." + payload + ".signature";
    }

    private String buildJwtToken() {
        return buildJwtToken(CUSTOMER_EMAIL);
    }

    private APIGatewayProxyRequestEvent buildRequest(String token, String body) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        if (token != null) {
            request.setHeaders(Map.of("Authorization", "Bearer " + token));
        }
        request.setBody(body);
        return request;
    }

    private String requestBody(String locationId, String tableNumber, String date, String guestsNumber, String timeFrom, String timeTo) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "locationId", locationId,
                "tableNumber", tableNumber,
                "date", date,
                "guestsNumber", guestsNumber,
                "timeFrom", timeFrom,
                "timeTo", timeTo
        ));
    }

    private String requestBody(String locationId, String tableNumber, String date, String timeFrom, String timeTo) throws Exception {
        return requestBody(locationId, tableNumber, date, "2", timeFrom, timeTo);
    }

    private static void createTable(String tableId, String locationId, String tableNumber) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("tableId", DynamoDbMapper.str(tableId));
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("tableNumber", DynamoDbMapper.num(tableNumber));
        item.put("capacity", DynamoDbMapper.num("4"));
        item.put("waiterId", DynamoDbMapper.str(WAITER_EMAIL));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + TABLES_TABLE_NAME)
                .item(item)
                .build());

        createdTables.put(tableId, tableId);
    }

    private static void createReservation(String reservationId,
                                            String waiterId,
                                            String tableId,
                                            String locationId,
                                            String startTime,
                                            String endTime) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", DynamoDbMapper.str(reservationId));
        item.put("customerId", DynamoDbMapper.str("other@example.com"));
        item.put("waiterId", DynamoDbMapper.str(waiterId));
        item.put("tableId", DynamoDbMapper.str(tableId));
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("guestsCount", DynamoDbMapper.num("2"));
        item.put("startTime", DynamoDbMapper.str(startTime));
        item.put("endTime", DynamoDbMapper.str(endTime));
        item.put("status", DynamoDbMapper.str("Reserved"));
        item.put("isAnonymous", DynamoDbMapper.bool(false));
        item.put("createdBy", DynamoDbMapper.str("Customer"));
        item.put("createdAt", DynamoDbMapper.str(DynamoDbMapper.now()));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                .item(item)
                .build());

        createdReservations.put(reservationId, reservationId);
    }

    private static Map<String, AttributeValue> getReservationFromDynamoDB(String reservationId) {
        ScanResponse response = dynamoDB.scan(ScanRequest.builder()
                .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                .filterExpression("reservationId = :id")
                .expressionAttributeValues(Map.of(
                        ":id", DynamoDbMapper.str(reservationId)
                ))
                .build());

        return response.count() > 0 ? response.items().get(0) : null;
    }

    private static void deleteReservationFromDynamoDB(String reservationId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                    .key(Map.of("reservationId", DynamoDbMapper.str(reservationId)))
                    .build());
        } catch (Exception e) {
            System.out.println("Could not delete reservation: " + reservationId);
        }
    }

    private static void deleteTableFromDynamoDB(String tableId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + TABLES_TABLE_NAME)
                    .key(Map.of("tableId", DynamoDbMapper.str(tableId)))
                    .build());
        } catch (Exception e) {
            System.out.println("Could not delete table: " + tableId);
        }
    }

    // ===== SUCCESS =====

    @Test
    void shouldCreateReservationAndPersistIt() throws Exception {
        String locationId = "integ-loc-create-" + UUID.randomUUID();
        String tableId = "integ-table-create-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber);

        String body = requestBody(locationId, tableNumber, RESERVATION_DATE, "11:45", "13:15");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(), body),
                context,
                Map.of()
        );

        if (response.getStatusCode() != 200) {
            System.out.println("ERROR - Expected 200 but got " + response.getStatusCode());
            System.out.println("Response body: " + response.getBody());
        }
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));

        Map<?, ?> responseBody = objectMapper.readValue(response.getBody(), Map.class);
        String reservationId = String.valueOf(responseBody.get("reservationId"));
        createdReservations.put(reservationId, reservationId);

        assertEquals(CUSTOMER_EMAIL, responseBody.get("customerId"));
        assertEquals(WAITER_EMAIL, responseBody.get("waiterId"));
        assertEquals(tableId, responseBody.get("tableId"));
        assertEquals(RESERVATION_DATE, responseBody.get("date"));
        assertEquals("11:45-13:15", responseBody.get("time"));
        assertEquals(2, responseBody.get("guests"));
        assertEquals("Reserved", responseBody.get("status"));

        Map<String, AttributeValue> saved = getReservationFromDynamoDB(reservationId);
        assertNotNull(saved);
        assertEquals(CUSTOMER_EMAIL, saved.get("customerId").s());
        assertEquals(WAITER_EMAIL, saved.get("waiterId").s());
        assertEquals(tableId, saved.get("tableId").s());
        assertEquals(locationId, saved.get("locationId").s());
        assertEquals("2", saved.get("guestsCount").n());
        assertEquals(RESERVATION_DATE + "T11:45:00Z", saved.get("startTime").s());
        assertEquals(RESERVATION_DATE + "T13:15:00Z", saved.get("endTime").s());
    }

    // ===== AUTH/VALIDATION =====

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "11:45", "13:15");
        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(null, body), context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
    }

    @Test
    void shouldReturn400WhenRequiredFieldsAreMissing() throws Exception {
        String token = buildJwtToken();
        String body = objectMapper.writeValueAsString(Map.of(
                "locationId", "loc-x",
                "tableNumber", "1",
                "date", RESERVATION_DATE,
                "guestsNumber", "2",
                "timeFrom", "12:00"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing required fields"));
    }

    @Test
    void shouldReturn400WhenTableNumberIsNotNumeric() throws Exception {
        String token = buildJwtToken();
        String body = requestBody("loc-x", "abc", RESERVATION_DATE, "11:45", "13:15");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("tableNumber must be a valid number"));
    }

    /**
     * Reservation in the past
     */
    @Test
    void shouldReturn400WhenReservationStartTimeIsInThePast() throws Exception {
        String locationId = "integ-loc-past-" + UUID.randomUUID();
        String tableId = "integ-table-past-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber);

        String yesterday = LocalDate.now().minusDays(1).toString();
        String body = requestBody(locationId, tableNumber, yesterday, "11:45", "13:15");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(), body),
                context,
                Map.of()
        );

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation time cannot be in the past"));
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() {
        String token = buildJwtToken();
        APIGatewayProxyRequestEvent request = buildRequest(token,
                "{\"locationId\":\"loc-1\",\"tableNumber\":\"1\",\"date\":\"" + RESERVATION_DATE + "\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\",\"unknownField\":\"oops\"}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
    }

    // ===== CONFLICTS =====

    @Test
    void shouldReturn404WhenTableNotFound() throws Exception {
        String token = buildJwtToken();
        String body = requestBody("integ-loc-missing-" + UUID.randomUUID(), "999999", RESERVATION_DATE, "11:45", "13:15");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    @Test
    void shouldReturn409WhenReservationOverlapsExisting() throws Exception {
        String locationId = "integ-loc-conflict-" + UUID.randomUUID();
        String tableId = "integ-table-conflict-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber);

        createReservation(
                "integ-existing-conflict-" + UUID.randomUUID(),
                WAITER_EMAIL,
                tableId,
                locationId,
                CONFLICT_DATE + "T11:45:00Z",
                CONFLICT_DATE + "T13:15:00Z"
        );

        String body = requestBody(locationId, tableNumber, CONFLICT_DATE, "2", "11:45", "13:15");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(), body),
                context,
                Map.of()
        );

        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("already booked"));
    }

    @Test
    void shouldAllowReservationWhenStartsExactlyAfterCleanupGap() throws Exception {
        String locationId = "integ-loc-gap-" + UUID.randomUUID();
        String tableId = "integ-table-gap-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber);

        createReservation(
                "integ-existing-gap-" + UUID.randomUUID(),
                WAITER_EMAIL,
                tableId,
                locationId,
                BOUNDARY_DATE + "T13:30:00Z",
                BOUNDARY_DATE + "T15:00:00Z"
        );

        String body = requestBody(locationId, tableNumber, BOUNDARY_DATE, "15:15", "16:45");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(), body),
                context,
                Map.of()
        );

        assertEquals(200, response.getStatusCode());
        Map<?, ?> responseBody = objectMapper.readValue(response.getBody(), Map.class);
        String reservationId = String.valueOf(responseBody.get("reservationId"));
        createdReservations.put(reservationId, reservationId);
    }

    @Test
    void shouldReturn401WhenTokenPayloadCannotBeParsed() throws Exception {
        String invalidToken = "header.not-base64.signature";
        String body = requestBody("loc-x", "1", BASE_TEST_DATE.plusDays(7).toString(), "11:45", "13:15");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(invalidToken, body),
                context,
                Map.of()
        );

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Failed to parse JWT payload"));
    }
}
