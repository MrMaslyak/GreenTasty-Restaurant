package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.reservations.CreateClientReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.scheduler.SchedulerClient;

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

class CreateClientReservationHandlerIntegrationTest {
    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static CreateClientReservationHandler handler;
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
            handler = initHandler(tablePrefix, dynamoDB);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            System.out.println("CreateReservationHandlerIntegrationTest setUp completed");
        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    private static CreateClientReservationHandler initHandler(String tablePrefix, DynamoDbClient dynamoDB) {
        var reservationRepository = new ReservationRepository(tablePrefix, dynamoDB);
        var tableRepository = new TableRepository(dynamoDB, tablePrefix);
        var feedbackRepository = new FeedbackRepository(dynamoDB, tablePrefix);
        var locationRepository = new LocationRepository(dynamoDB, tablePrefix);
        var userRepository = new UserRepository(dynamoDB, tablePrefix);
        var staffRepository = new com.restaurantbackendapp.repository.StaffRepository(dynamoDB, tablePrefix);

        var reservationService = new ReservationService(reservationRepository,
                tableRepository, feedbackRepository, locationRepository, userRepository, staffRepository);

        // FIX: Mock the SchedulerClient to prevent NPEs during integration tests
        SchedulerClient mockSchedulerClient = mock(SchedulerClient.class);
        ReservationSchedulerService reservationSchedulerService = new ReservationSchedulerService(mockSchedulerClient);

        return new CreateClientReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    @AfterAll
    static void tearDown() {
        createdReservations.values().forEach(CreateClientReservationHandlerIntegrationTest::deleteReservationFromDynamoDB);
        createdTables.values().forEach(CreateClientReservationHandlerIntegrationTest::deleteTableFromDynamoDB);
        if (dynamoDB != null) {
            dynamoDB.close();
        }
    }

    // ===== HELPERS =====

    private String buildJwtToken(String email) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes());
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email
                        + "\",\"cognito:groups\":[\"CUSTOMER\"]}").getBytes()); // ← add this
        return header + "." + payload + ".signature";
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

    private static String createTable(String tableId, String locationId, String tableNumber, String waiterId) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("tableId", DynamoDbMapper.str(tableId));
        item.put("locationId", DynamoDbMapper.str(locationId));
        item.put("tableNumber", DynamoDbMapper.num(tableNumber));
        item.put("capacity", DynamoDbMapper.num("4")); // Увага: Місткість стола = 4
        item.put("waiterId", DynamoDbMapper.str(waiterId));

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + TABLES_TABLE_NAME)
                .item(item)
                .build());

        createdTables.put(tableId, tableId);
        return tableId;
    }

    private static String createReservation(String reservationId,
                                            String customerId,
                                            String waiterId,
                                            String tableId,
                                            String locationId,
                                            String startTime,
                                            String endTime,
                                            ReservationStatus status) {
        var reservation = new Reservation(
                reservationId,
                customerId,
                waiterId,
                tableId,
                locationId,
                2,
                startTime,
                endTime,
                status,
                false,
                UserRole.CUSTOMER,
                LocalDate.now().toString()
        );
        var item = ReservationMapper.toAttributeValue(reservation);

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + RESERVATIONS_TABLE_NAME)
                .item(item)
                .build());

        createdReservations.put(reservationId, reservationId);
        return reservationId;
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
        createTable(tableId, locationId, tableNumber, WAITER_EMAIL);

        String body = requestBody(locationId, tableNumber, RESERVATION_DATE, "2", "13:30", "15:00");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(CUSTOMER_EMAIL), body),
                context,
                Map.of()
        );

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
        assertEquals("13:30-15:00", responseBody.get("time"));
        assertEquals(2, responseBody.get("guests"));
        assertEquals(ReservationStatus.RESERVED.toString(), responseBody.get("status"));

        Map<String, AttributeValue> saved = getReservationFromDynamoDB(reservationId);
        assertNotNull(saved);
        assertEquals(CUSTOMER_EMAIL, saved.get("customerId").s());
        assertEquals(WAITER_EMAIL, saved.get("waiterId").s());
        assertEquals(tableId, saved.get("tableId").s());
        assertEquals(locationId, saved.get("locationId").s());
        assertEquals("2", saved.get("guestsCount").n());
        assertEquals(RESERVATION_DATE + "T13:30:00Z", saved.get("startTime").s());
        assertEquals(RESERVATION_DATE + "T15:00:00Z", saved.get("endTime").s());
    }

    // ===== AUTH/VALIDATION =====

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "2", "12:00", "13:30");
        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(null, body), context, Map.of());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
    }

    @Test
    void shouldReturn400WhenRequiredFieldsAreMissing() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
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
        String token = buildJwtToken(CUSTOMER_EMAIL);
        String body = requestBody("loc-x", "abc", RESERVATION_DATE, "2", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("tableNumber must be a valid number"));
    }

    @Test
    void shouldReturn400WhenGuestsNumberIsNotNumeric() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "-10i", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests count must be a valid positive number."));
    }

    @Test
    void shouldReturn400WhenGuestsNumberIsNegativeOrZero() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "0", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests count must be a valid positive number."));
    }

    @Test
    void shouldReturn400WhenGuestsNumberExceedsTableCapacity() throws Exception {
        String locationId = "integ-loc-cap-" + UUID.randomUUID();
        String tableId = "integ-table-cap-" + UUID.randomUUID();
        String tableNumber = "555";
        createTable(tableId, locationId, tableNumber, WAITER_EMAIL); // Створює стіл на 4 місця

        String token = buildJwtToken(CUSTOMER_EMAIL);
        // Запитуємо на 6 людей для 4-місного стола
        String body = requestBody(locationId, tableNumber, RESERVATION_DATE, "6", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("is not enough for 6 guests"));
    }

    @Test
    void shouldReturn400WhenTimeOutsideWorkingHours() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        // Запит на 08:00 (до відкриття)
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "2", "08:00", "09:30");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid time slot"));
    }

    @Test
    void shouldReturn400WhenTimeDurationNot90Mins() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        // Запит на 60 хвилин замість 90 (12:00 - 13:00)
        String body = requestBody("loc-x", "1", RESERVATION_DATE, "2", "12:00", "13:00");

        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid time slot"));
    }

    @Test
    void shouldReturn400WhenReservationStartTimeIsInThePast() throws Exception {
        String locationId = "integ-loc-past-" + UUID.randomUUID();
        String tableId = "integ-table-past-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber, WAITER_EMAIL);

        String yesterday = LocalDate.now().minusDays(1).toString();
        String body = requestBody(locationId, tableNumber, yesterday, "2", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(CUSTOMER_EMAIL), body),
                context,
                Map.of()
        );

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation time cannot be in the past"));
    }

    @Test
    void shouldReturn400WhenUnknownFieldProvided() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        APIGatewayProxyRequestEvent request = buildRequest(token,
                "{\"locationId\":\"loc-1\",\"tableNumber\":\"1\",\"date\":\"" + RESERVATION_DATE + "\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\",\"unknownField\":\"oops\"}");

        APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of());

        assertEquals(400, response.getStatusCode());
    }

    // ===== CONFLICTS =====

    @Test
    void shouldReturn404WhenTableNotFound() throws Exception {
        String token = buildJwtToken(CUSTOMER_EMAIL);
        String body = requestBody("integ-loc-missing-" + UUID.randomUUID(), "999999", RESERVATION_DATE, "2", "13:30", "15:00");
        APIGatewayProxyResponseEvent response = handler.handle(buildRequest(token, body), context, Map.of());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Table not found"));
    }

    @Test
    void shouldReturn409WhenReservationOverlapsExisting() throws Exception {
        String locationId = "integ-loc-conflict-" + UUID.randomUUID();
        String tableId = "integ-table-conflict-" + UUID.randomUUID();
        String tableNumber = String.valueOf(100000 + (int) (Math.random() * 800000));
        createTable(tableId, locationId, tableNumber, WAITER_EMAIL);

        createReservation(
                "integ-existing-conflict-" + UUID.randomUUID(),
                "other@example.com",
                WAITER_EMAIL,
                tableId,
                locationId,
                CONFLICT_DATE + "T13:30:00Z",
                CONFLICT_DATE + "T15:00:00Z",
                ReservationStatus.RESERVED
        );

        String body = requestBody(locationId, tableNumber, CONFLICT_DATE, "2", "13:30", "15:00");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(CUSTOMER_EMAIL), body),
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
        createTable(tableId, locationId, tableNumber, WAITER_EMAIL);

        createReservation(
                "integ-existing-gap-" + UUID.randomUUID(),
                "other@example.com",
                WAITER_EMAIL,
                tableId,
                locationId,
                BOUNDARY_DATE + "T12:00:00Z",
                BOUNDARY_DATE + "T13:30:00Z",
                ReservationStatus.RESERVED
        );

        String body = requestBody(locationId, tableNumber, BOUNDARY_DATE, "2", "13:45", "15:15");
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(buildJwtToken(CUSTOMER_EMAIL), body),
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
        String body = requestBody("loc-x", "1", BASE_TEST_DATE.plusDays(7).toString(), "2", "12:00", "13:30");

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(invalidToken, body),
                context,
                Map.of()
        );

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Failed to parse JWT payload"));
    }
}
