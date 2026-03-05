package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetReservationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import com.restaurantbackendapp.util.JWTUtil;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class GetReservationHandlerTest {

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private GetReservationHandler handler;
    private ObjectMapper objectMapper;

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String TEST_EMAIL = "user@example.com";
    private static final String TEST_TOKEN = "Bearer test.jwt.token";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        objectMapper = new ObjectMapper();
        handler = new GetReservationHandler(objectMapper, dynamoDB, TABLE_PREFIX);
    }

    // ===== HELPERS =====

    private APIGatewayProxyRequestEvent requestWithToken() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", TEST_TOKEN));
        return request;
    }

    private static Map<String, AttributeValue> createReservationItem(
            String reservationId,
            String customerId,
            String status,
            String locationId,
            String startTime,
            String endTime,
            Integer guestsCount
    ) {
        return Map.of(
                "reservationId", AttributeValue.builder().s(reservationId).build(),
                "customerId", AttributeValue.builder().s(customerId).build(),
                "status", AttributeValue.builder().s(status).build(),
                "locationId", AttributeValue.builder().s("loc-1").build(),
                "startTime", AttributeValue.builder().s(startTime).build(),
                "endTime", AttributeValue.builder().s(endTime).build(),
                "guestsCount", AttributeValue.builder().n(guestsCount.toString()).build()
        );
    }

    private static Map<String, AttributeValue> createFeedbackItem(
            String feedbackId,
            String reservationId,
            String comment,
            String createdAt,
            String firstName,
            String lastName,
            Boolean isAnonymous,
            Boolean isModerated,
            String locationId,
            Integer rating,
            String type
    ) {
        return Map.ofEntries(
                Map.entry("feedbackId", AttributeValue.builder().s(feedbackId).build()),
                Map.entry("reservationId", AttributeValue.builder().s(reservationId).build()),
                Map.entry("comment", AttributeValue.builder().s(comment).build()),
                Map.entry("createdAt", AttributeValue.builder().s(createdAt).build()),
                Map.entry("firstName", AttributeValue.builder().s(firstName).build()),
                Map.entry("lastName", AttributeValue.builder().s(lastName).build()),
                Map.entry("isAnonymous", AttributeValue.builder().bool(isAnonymous).build()),
                Map.entry("isModerated", AttributeValue.builder().bool(isModerated).build()),
                Map.entry("locationId", AttributeValue.builder().s(locationId).build()),
                Map.entry("rating", AttributeValue.builder().n(rating.toString()).build()),
                Map.entry("type", AttributeValue.builder().s(type).build())
        );
    }

    // ===== SUCCESS =====

    @Test
    void shouldReturn200WithReservationsWhenUserHasReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T14:00:00", "2024-06-01T16:00:00", 4),
                    createReservationItem("res-2", TEST_EMAIL, "PENDING", "456 Oak Ave",
                            "2024-06-02T18:00:00", "2024-06-02T20:00:00", 2)
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            assertNotNull(response.getBody());
            List<?> reservations = objectMapper.readValue(response.getBody(), List.class);
            assertEquals(2, reservations.size());
        }
    }

    @Test
    void shouldReturn200WithEmptyListWhenUserHasNoReservations() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            assertEquals("[]", response.getBody());
        }
    }

    @Test
    void shouldParseReservationFieldsCorrectly() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2026-01-01T14:00:00", "2026-01-01T16:00:00", 4)
            );

            List<Map<String, AttributeValue>> locationItems = List.of(
                    Map.of(
                            "locationId", AttributeValue.builder().s("loc-1").build(),
                            "address",    AttributeValue.builder().s("123 Main St").build()
                    )
            );
            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).count(0).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(locationItems).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            String body = response.getBody();
            assertTrue(body.contains("\"reservationId\":\"res-1\""));
            assertTrue(body.contains("\"status\":\"CONFIRMED\""));
            assertTrue(body.contains("\"locationAddress\":\"123 Main St\""));
            assertTrue(body.contains("\"date\":\"2026-01-01\""));
            assertTrue(body.contains("\"timeSlot\":\"14:00:00 - 16:00:00\""));
            assertTrue(body.contains("\"guestsNumber\":4"));
            assertTrue(body.contains("\"preOrder\":0"));
        }
    }

    @Test
    void shouldFormatTimeSlotCorrectly() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T10:00:00", "2024-06-01T12:30:00", 2)
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("10:00:00 - 12:30:00"));
        }
    }

    @Test
    void shouldIncludePreOrderCountFromOrdersTable() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T14:00:00", "2024-06-01T16:00:00", 4)
            );

            List<Map<String, AttributeValue>> orderItems = List.of(
                    Map.of("orderId", AttributeValue.builder().s("ord-1").build(),
                            "reservationId", AttributeValue.builder().s("res-1").build()),
                    Map.of("orderId", AttributeValue.builder().s("ord-2").build(),
                            "reservationId", AttributeValue.builder().s("res-1").build()),
                    Map.of("orderId", AttributeValue.builder().s("ord-3").build(),
                            "reservationId", AttributeValue.builder().s("res-1").build())
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(orderItems).count(3).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("\"preOrder\":3"));
        }
    }

    @Test
    void shouldIncludeFeedbacksForReservation() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T14:00:00", "2024-06-01T16:00:00", 4)
            );

            List<Map<String, AttributeValue>> feedbackItems = List.of(
                    createFeedbackItem("fb-1", "res-1", "Great food!", "2024-06-01T17:00:00",
                            "John", "Doe", false, true, "loc-1", 5, "FOOD")
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(feedbackItems).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            String body = response.getBody();
            assertTrue(body.contains("\"feedbackId\":\"fb-1\""));
            assertTrue(body.contains("\"comment\":\"Great food!\""));
            assertTrue(body.contains("\"firstName\":\"John\""));
            assertTrue(body.contains("\"lastName\":\"Doe\""));
            assertTrue(body.contains("\"rating\":5"));
            assertTrue(body.contains("\"type\":\"FOOD\""));
        }
    }

    @Test
    void shouldIncludeMultipleFeedbacksForSingleReservation() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T14:00:00", "2024-06-01T16:00:00", 4)
            );

            List<Map<String, AttributeValue>> feedbackItems = List.of(
                    createFeedbackItem("fb-1", "res-1", "Great food!", "2024-06-01T17:00:00",
                            "John", "Doe", false, true, "loc-1", 5, "FOOD"),
                    createFeedbackItem("fb-2", "res-1", "Nice service", "2024-06-01T17:05:00",
                            "Jane", "Smith", true, false, "loc-1", 4, "SERVICE")
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build())
                    .thenReturn(ScanResponse.builder().items(feedbackItems).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());

            List<Map<String, Object>> reservations = objectMapper.readValue(
                    response.getBody(), new TypeReference<>() {});
            assertEquals(1, reservations.size());
            List<?> feedbacks = (List<?>) reservations.get(0).get("feedbacks");
            assertEquals(2, feedbacks.size());
        }
    }

    @Test
    void shouldReturnZeroPreOrderWhenNoOrdersExist() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            List<Map<String, AttributeValue>> reservationItems = List.of(
                    createReservationItem("res-1", TEST_EMAIL, "CONFIRMED", "123 Main St",
                            "2024-06-01T14:00:00", "2024-06-01T16:00:00", 4)
            );

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(reservationItems).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).count(0).build())
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("\"preOrder\":0"));
        }
    }

    @Test
    void shouldHaveCorsHeadersInSuccessResponse() throws Exception {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertNotNull(response.getHeaders());
            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
            assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
            assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
        }
    }

    // ===== BAD REQUEST 400 =====

    @Test
    void shouldReturn400WhenAuthorizationHeaderIsMissing() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any()))
                    .thenThrow(new NullPointerException("Missing Authorization header"));

            APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing or invalid token"));
        }
    }

    @Test
    void shouldReturn400WhenTokenIsInvalid() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn("invalid.token");
            jwtUtil.when(() -> JWTUtil.extractEmail(eq("invalid.token"), any()))
                    .thenThrow(new com.restaurantbackendapp.exception.InvalidTokenException("Token is invalid"));

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing or invalid token"));
        }
    }

    @Test
    void shouldHaveCorsHeadersIn400Response() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any()))
                    .thenThrow(new NullPointerException("Missing header"));

            APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

            assertEquals(400, response.getStatusCode());
            assertNotNull(response.getHeaders());
            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        }
    }

    // ===== SERVER ERROR 500 =====

    @Test
    void shouldReturn500WhenDynamoDbThrowsException() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenThrow(new RuntimeException("DynamoDB connection failed"));

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(500, response.getStatusCode());
            assertTrue(response.getBody().contains("Internal server error"));
        }
    }

    @Test
    void shouldReturn500WhenDynamoDbThrowsRuntimeException() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenThrow(new IllegalStateException("Unexpected state"));

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(500, response.getStatusCode());
            assertTrue(response.getBody().contains("Internal server error"));
        }
    }

    @Test
    void shouldHaveCorsHeadersIn500Response() {
        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(any())).thenReturn(TEST_TOKEN);
            jwtUtil.when(() -> JWTUtil.extractEmail(eq(TEST_TOKEN), any())).thenReturn(TEST_EMAIL);

            when(dynamoDB.scan(any(ScanRequest.class)))
                    .thenThrow(new RuntimeException("DB error"));

            APIGatewayProxyResponseEvent response = handler.handle(requestWithToken(), context, null);

            assertEquals(500, response.getStatusCode());
            assertNotNull(response.getHeaders());
            assertEquals("application/json", response.getHeaders().get("Content-Type"));
            assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        }
    }

    // ===== METHOD & PATH =====

    @Test
    void shouldReturnCorrectMethodAndPath() {
        assertEquals("GET", handler.method());
        assertEquals("/reservations", handler.path());
    }
}