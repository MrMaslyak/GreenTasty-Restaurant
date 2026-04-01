package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.reservations.CancelReservationHandler;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.*;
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

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CancelReservationHandlerIntegrationTest {

    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static CancelReservationHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    private static final String TABLE_NAME = "Reservations";
    private static final String CUSTOMER_EMAIL = "john@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String OTHER_EMAIL = "admin@example.com";
    private static final String TABLE_ID = "tbl-001";
    private static final String LOCATION_ID = "loc-001";
    private static final String FUTURE_START_TIME = "2099-01-01T12:00:00.000Z";
    private static final String FUTURE_END_TIME = "2099-01-01T14:00:00.000Z";
    private static final String PAST_START_TIME = "2000-01-01T12:00:00.000Z";
    private static final String PAST_END_TIME = "2000-01-01T14:00:00.000Z";
    private static final String STAFF_TABLE_NAME = "StaffEmailList";
    private static final Map<String, String> createdStaff = new HashMap<>();
    private static final String OTHER_WAITER_EMAIL = "alien-waiter@example.com";
    private static final String OTHER_LOCATION_ID = "loc-999";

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

            objectMapper = new ObjectMapper();
            handler = initHandler(tablePrefix, dynamoDB);

            context = mock(Context.class);
            LambdaLogger logger = mock(LambdaLogger.class);
            when(context.getLogger()).thenReturn(logger);

            createStaffInDynamoDB(WAITER_EMAIL, LOCATION_ID);
            createStaffInDynamoDB(OTHER_WAITER_EMAIL, OTHER_LOCATION_ID);
            System.out.println("CancelReservationHandlerIntegrationTest setUp completed");

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    private static CancelReservationHandler initHandler(String tablePrefix, DynamoDbClient dynamoDB) {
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

        return new CancelReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    @AfterAll
    static void tearDown() {
        createdReservations.values().forEach(CancelReservationHandlerIntegrationTest::deleteReservationFromDynamoDB);
        createdStaff.values().forEach(CancelReservationHandlerIntegrationTest::deleteStaffFromDynamoDB);
        dynamoDB.close();
    }

    // ===== HELPERS =====

    private String buildJwtToken(String email) {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + email + "\"}").getBytes());
        return "header." + payload + ".signature";
    }

    private APIGatewayProxyRequestEvent buildRequest(String email) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + buildJwtToken(email)));
        return request;
    }

    private static String createReservation(String reservationId,
                                            String customerEmail,
                                            String waiterEmail,
                                            String startTime,
                                            String endTime,
                                            ReservationStatus status) {
        var reservation = new Reservation(
                reservationId,
                customerEmail,
                waiterEmail,
                TABLE_ID,
                LOCATION_ID,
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
                .tableName(tablePrefix + "-" + TABLE_NAME)
                .item(item)
                .build());

        createdReservations.put(reservationId, reservationId);
        return reservationId;
    }

    private static Map<String, AttributeValue> getReservationFromDynamoDB(String reservationId) {
        ScanResponse response = dynamoDB.scan(ScanRequest.builder()
                .tableName(tablePrefix + "-" + TABLE_NAME)
                .filterExpression("reservationId = :id")
                .expressionAttributeValues(Map.of(
                        ":id", AttributeValue.builder().s(reservationId).build()
                ))
                .build());

        return response.count() > 0 ? response.items().get(0) : null;
    }

    private static void deleteReservationFromDynamoDB(String reservationId) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + TABLE_NAME)
                    .key(Map.of("reservationId", AttributeValue.builder().s(reservationId).build()))
                    .build());
        } catch (Exception e) {
            System.out.println("Could not delete reservation: " + reservationId);
        }
    }

    private static void createStaffInDynamoDB(String email, String locationId) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("email", AttributeValue.builder().s(email).build());
        item.put("locationId", AttributeValue.builder().s(locationId).build());
        item.put("role", AttributeValue.builder().s("WAITER").build());

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tablePrefix + "-" + STAFF_TABLE_NAME)
                .item(item)
                .build());

        createdStaff.put(email, email);
    }

    private static void deleteStaffFromDynamoDB(String email) {
        try {
            dynamoDB.deleteItem(DeleteItemRequest.builder()
                    .tableName(tablePrefix + "-" + STAFF_TABLE_NAME)
                    .key(Map.of("email", AttributeValue.builder().s(email).build()))
                    .build());
        } catch (Exception e) {
            System.out.println("Could not delete staff: " + email);
        }
    }

    // ===== SUCCESS =====

    @Test
    @Order(1)
    void shouldCancelReservationWhenCallerIsCustomer() {
        String reservationId = "integ-cancel-customer-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains(reservationId));
        assertTrue(response.getBody().contains(ReservationStatus.CANCELED.toString()));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.CANCELED.toString(), item.get("status").s());
    }

    @Test
    @Order(2)
    void shouldCancelReservationWhenCallerIsWaiter() {
        String reservationId = "integ-cancel-waiter-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(WAITER_EMAIL), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains(ReservationStatus.CANCELED.toString()));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.CANCELED.toString(), item.get("status").s());
    }

    @Test
    @Order(3)
    void shouldReturnAllFieldsInCancelledResponse() throws Exception {
        String reservationId = "integ-cancel-fields-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", reservationId)
        );

        assertEquals(200, response.getStatusCode());
        Map<?, ?> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals(reservationId, body.get("reservationId"));
        assertEquals(CUSTOMER_EMAIL, body.get("customerId"));
        assertEquals(WAITER_EMAIL, body.get("waiterId"));
        assertEquals(TABLE_ID, body.get("tableId"));
        assertEquals(LOCATION_ID, body.get("locationId"));
        assertEquals(2, body.get("guestsCount"));
        assertEquals(FUTURE_START_TIME, body.get("startTime"));
        assertEquals(FUTURE_END_TIME, body.get("endTime"));
        assertEquals(ReservationStatus.CANCELED.toString(), body.get("status"));
        assertEquals(UserRole.CUSTOMER.toString(), body.get("createdBy"));
        assertNotNull(body.get("createdAt"));
    }

    @Test
    @Order(4)
    void shouldPersistCancelledStatusInDynamoDB() {
        String reservationId = "integ-cancel-persist-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        handler.handle(buildRequest(CUSTOMER_EMAIL), context, Map.of("id", reservationId));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.CANCELED.toString(), item.get("status").s());
        assertEquals(CUSTOMER_EMAIL, item.get("customerId").s());
        assertEquals(WAITER_EMAIL, item.get("waiterId").s());
        assertEquals(FUTURE_START_TIME, item.get("startTime").s());
    }

    @Test
    @Order(5)
    void shouldHaveCorsHeadersInSuccessResponse() {
        String reservationId = "integ-cancel-cors-ok-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", reservationId)
        );

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    // ===== NOT FOUND 404 =====

    @Test
    @Order(6)
    void shouldReturn404WhenReservationDoesNotExist() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", "non-existent-id-" + UUID.randomUUID())
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
    }

    // ===== FORBIDDEN 403 =====

    @Test
    @Order(7)
    void shouldReturn403WhenCallerIsNeitherCustomerNorWaiter() {
        String reservationId = "integ-cancel-403-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(OTHER_EMAIL), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Access denied"));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.RESERVED.toString(), item.get("status").s());
    }

    // ===== BAD REQUEST 400 =====

    @Test
    @Order(8)
    void shouldReturn400WhenCancellingPastReservation() {
        String reservationId = "integ-cancel-400-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, PAST_START_TIME, PAST_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Only reservations with status RESERVED can be cancelled"));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.RESERVED.toString(), item.get("status").s());
    }

    // ===== UNAUTHORIZED 401 =====

    @Test
    @Order(9)
    void shouldReturn401WhenAuthorizationHeaderIsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of());

        APIGatewayProxyResponseEvent response = handler.handle(
                request, context, Map.of("id", "any-id")
        );

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Authorization header is required"));
    }

    @Test
    @Order(10)
    void shouldReturn401WhenHeadersAreNull() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(null);

        APIGatewayProxyResponseEvent response = handler.handle(
                request, context, Map.of("id", "any-id")
        );

        assertEquals(401, response.getStatusCode());
    }

    // ===== CORS on error =====

    @Test
    @Order(11)
    void shouldHaveCorsHeadersInErrorResponse() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL), context, Map.of("id", "non-existent-id-" + UUID.randomUUID())
        );

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
    }

    @Test
    @Order(14)
    void shouldReturn403WhenWaiterIsFromDifferentLocation() {
        String reservationId = "integ-cancel-diff-loc-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(OTHER_WAITER_EMAIL), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());

        assertEquals(403, response.getStatusCode());

        assertTrue(response.getBody().contains("You are not allowed to modify reservations for this location"));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(ReservationStatus.RESERVED.toString(), item.get("status").s());
    }

    // ===== METHOD & PATH =====

    @Test
    @Order(12)
    void shouldReturnDeleteMethod() {
        assertEquals("DELETE", handler.method());
    }

    @Test
    @Order(13)
    void shouldReturnCorrectPath() {
        assertEquals("/reservations/{id}", handler.path());
    }
}