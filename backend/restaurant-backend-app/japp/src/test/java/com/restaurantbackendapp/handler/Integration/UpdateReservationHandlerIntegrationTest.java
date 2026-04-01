package com.restaurantbackendapp.handler.Integration;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.Integration.util.AwsTestCredentialsProvider;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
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
class UpdateReservationHandlerIntegrationTest {

    private static String tablePrefix;
    private static DynamoDbClient dynamoDB;
    private static UpdateReservationHandler handler;
    private static Context context;
    private static ObjectMapper objectMapper;

    private static final String TABLE_NAME = "Reservations";
    private static final String CUSTOMER_EMAIL = "john@example.com";
    private static final String WAITER_EMAIL = "waiter@example.com";
    private static final String OTHER_EMAIL = "admin@example.com";
    private static final String TABLE_ID = "tbl-001";
    private static final String LOCATION_ID = "loc-001";
    private static final String RESERVATION_ID = "integ-update-" + UUID.randomUUID();

    private static final String FUTURE_START_TIME = "2099-01-01T12:00:00.000Z";
    private static final String FUTURE_END_TIME = "2099-01-01T13:30:00.000Z";
    private static final String PAST_START_TIME = "2000-01-01T12:00:00.000Z";
    private static final String PAST_END_TIME = "2000-01-01T13:30:00.000Z";
    private static final String STAFF_TABLE_NAME = "StaffEmailList";
    private static final Map<String, String> createdStaff = new HashMap<>();
    // Valid 90-minute update body
    private static final String VALID_UPDATE_BODY =
            "{\"date\":\"2099-01-01\",\"timeFrom\":\"15:00\",\"timeTo\":\"16:30\",\"guestsNumber\":\"3\"}";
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
            System.out.println("UpdateReservationHandlerIntegrationTest setUp completed");

        } catch (Exception e) {
            System.out.println("setUp FAILED: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
            fail("setUp FAILED: " + e.getMessage());
        }
    }

    private static UpdateReservationHandler initHandler(String tablePrefix, DynamoDbClient dynamoDB) {
        var reservationRepository = new ReservationRepository(tablePrefix, dynamoDB);
        var tableRepository = new TableRepository(dynamoDB, tablePrefix);
        var feedbackRepository = new FeedbackRepository(dynamoDB, tablePrefix);
        var locationRepository = new LocationRepository(dynamoDB, tablePrefix);
        var userRepository = new UserRepository(dynamoDB, tablePrefix);
        var staffRepository = new com.restaurantbackendapp.repository.StaffRepository(dynamoDB, tablePrefix);

        var reservationService = new ReservationService(reservationRepository,
                tableRepository, feedbackRepository, locationRepository, userRepository, staffRepository);

        // FIX: Mock the SchedulerClient instead of passing null
        SchedulerClient mockSchedulerClient = mock(SchedulerClient.class);
        ReservationSchedulerService reservationSchedulerService = new ReservationSchedulerService(mockSchedulerClient);

        return new UpdateReservationHandler(objectMapper, reservationService, reservationSchedulerService);
    }

    @AfterAll
    static void tearDown() {
        createdReservations.values().forEach(UpdateReservationHandlerIntegrationTest::deleteReservationFromDynamoDB);
        createdStaff.values().forEach(UpdateReservationHandlerIntegrationTest::deleteStaffFromDynamoDB);
        dynamoDB.close();
    }

    // ===== HELPERS =====

    private APIGatewayProxyRequestEvent buildRequest(String callerEmail, String body) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        APIGatewayProxyRequestEvent.ProxyRequestContext ctx =
                new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of("claims", Map.of("email", callerEmail)));
        request.setRequestContext(ctx);

        String role = "CUSTOMER";
        if (callerEmail.equals(WAITER_EMAIL) || callerEmail.equals(OTHER_EMAIL)) {
            role = "WAITER";
        }

        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + callerEmail + "\",\"cognito:groups\":[\"" + role + "\"]}").getBytes());
        String fakeToken = "header." + payload + ".signature";

        request.setHeaders(Map.of("Authorization", "Bearer " + fakeToken));
        request.setBody(body);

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
    void shouldUpdateReservationWhenCallerIsCustomer() {

        createReservation(RESERVATION_ID, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", RESERVATION_ID)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains(RESERVATION_ID));
    }

    @Test
    @Order(2)
    void shouldUpdateReservationWhenCallerIsWaiter() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(WAITER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", RESERVATION_ID)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    @Order(3)
    void shouldReturnAllFieldsInUpdatedResponse() throws Exception {

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", RESERVATION_ID)
        );

        assertEquals(200, response.getStatusCode());
        Map<?, ?> body = objectMapper.readValue(response.getBody(), Map.class);
        assertEquals(RESERVATION_ID, body.get("reservationId"));
        assertEquals(CUSTOMER_EMAIL, body.get("customerId"));
        assertEquals(WAITER_EMAIL, body.get("waiterId"));
        assertEquals(TABLE_ID, body.get("tableId"));
        assertNotNull(body.get("date"));
        assertNotNull(body.get("time"));    // "15:00-16:30"
        assertNotNull(body.get("guests"));
        assertNotNull(body.get("status"));
    }


    @Test
    @Order(4)
    void shouldPersistUpdatedFieldsInDynamoDB() {

        handler.handle(buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", RESERVATION_ID));

        Map<String, AttributeValue> item = getReservationFromDynamoDB(RESERVATION_ID);
        assertNotNull(item);
        // guestsCount should be updated to 3
        assertEquals("3", item.get("guestsCount").n());
        // startTime and endTime should reflect the new date/time
        assertTrue(item.get("startTime").s().contains("2099-01-01"));
        assertTrue(item.get("startTime").s().contains("15:00"));
        assertTrue(item.get("endTime").s().contains("16:30"));
        // unchanged fields should remain
        assertEquals(CUSTOMER_EMAIL, item.get("customerId").s());
        assertEquals(WAITER_EMAIL, item.get("waiterId").s());
        assertEquals(TABLE_ID, item.get("tableId").s());
    }

    @Test
    @Order(5)
    void shouldUpdateOnlyGuestsWhenPartialBodyProvided() {

        String partialBody = "{\"guestsNumber\":\"4\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, partialBody), context, Map.of("id", RESERVATION_ID)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(200, response.getStatusCode());

        Map<String, AttributeValue> item = getReservationFromDynamoDB(RESERVATION_ID);
        assertNotNull(item);
        assertEquals("4", item.get("guestsCount").n());
        // startTime and endTime should be unchanged (taken from existing reservation)
        assertTrue(item.get("startTime").s().contains("2099-01-01"));
    }

    @Test
    @Order(6)
    void shouldHaveCorsHeadersInSuccessResponse() {

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", RESERVATION_ID)
        );

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    // ===== NOT FOUND 404 =====

    @Test
    @Order(7)
    void shouldReturn404WhenReservationDoesNotExist() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY),
                context,
                Map.of("id", "non-existent-id-" + UUID.randomUUID())
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation not found"));
    }

    // ===== FORBIDDEN 403 =====

    @Test
    @Order(8)
    void shouldReturn403WhenCallerIsNeitherCustomerNorWaiter() {
        String reservationId = "integ-update-403-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(OTHER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Access denied"));

        // Verify DynamoDB record is NOT updated
        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals("2", item.get("guestsCount").n());
    }

    // ===== BAD REQUEST 400 =====

    @Test
    @Order(9)
    void shouldReturn400WhenDurationIsNot90Minutes() {
        String reservationId = "integ-update-400-duration-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        String invalidBody = "{\"date\":\"2099-06-15\",\"timeFrom\":\"10:00\",\"timeTo\":\"12:00\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, invalidBody), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Reservation duration must be exactly 90 minutes"));

        // Verify DynamoDB record is NOT updated
        Map<String, AttributeValue> item = getReservationFromDynamoDB(reservationId);
        assertNotNull(item);
        assertEquals(FUTURE_START_TIME, item.get("startTime").s());
    }

    @Test
    @Order(10)
    void shouldReturn400WhenModificationIsWithin30MinutesOfStartTime() {
        String reservationId = "integ-update-400-past-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, PAST_START_TIME, PAST_END_TIME, ReservationStatus.RESERVED);

        String body = "{\"date\":\"2028-01-01\",\"timeFrom\":\"12:00\",\"timeTo\":\"13:30\",\"guestsNumber\":\"2\"}";
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, body), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Modification is not allowed less than 30 minutes before reservation time"));
    }

    // ===== CONFLICT 409 =====

    @Test
    @Order(11)
    void shouldReturn409WhenTableIsAlreadyBookedForSelectedTime() {
        // Create the reservation to be updated
        String reservationId = "integ-update-409-target-" + UUID.randomUUID();
        createReservation(reservationId, CUSTOMER_EMAIL, WAITER_EMAIL, FUTURE_START_TIME, FUTURE_END_TIME, ReservationStatus.RESERVED);

        // Create a conflicting reservation on the same table at the new target time
        String conflictingId = "integ-update-409-conflict-" + UUID.randomUUID();
        createReservation(conflictingId, "other-customer@example.com", WAITER_EMAIL,
                "2099-01-01T15:00:00.000Z", "2099-01-01T16:30:00.000Z", ReservationStatus.RESERVED);

        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY), context, Map.of("id", reservationId)
        );

        System.out.println("Response: " + response.getBody());
        assertEquals(409, response.getStatusCode());
        assertTrue(response.getBody().contains("This table is already booked for the selected time"));
    }

    // ===== UNAUTHORIZED 401 =====

    @Test
    @Order(12)
    void shouldReturn401WhenAuthorizerClaimsAreMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        APIGatewayProxyRequestEvent.ProxyRequestContext ctx =
                new APIGatewayProxyRequestEvent.ProxyRequestContext();
        ctx.setAuthorizer(Map.of()); // no claims
        request.setRequestContext(ctx);
        request.setBody(VALID_UPDATE_BODY);

        APIGatewayProxyResponseEvent response = handler.handle(
                request, context, Map.of("id", "any-id")
        );

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
    }

    // ===== CORS on error =====

    @Test
    @Order(13)
    void shouldHaveCorsHeadersInErrorResponse() {
        APIGatewayProxyResponseEvent response = handler.handle(
                buildRequest(CUSTOMER_EMAIL, VALID_UPDATE_BODY),
                context,
                Map.of("id", "non-existent-id-" + UUID.randomUUID())
        );

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
    }
}
