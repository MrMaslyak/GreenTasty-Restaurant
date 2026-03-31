package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.feedback.GetFeedbacksByReservationHandler;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.service.FeedbackService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetFeedbacksByReservationHandlerTest {

    private GetFeedbacksByReservationHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private FeedbackService feedbackService;

    @Mock
    private Context context;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token";
    private final String validEmail = "user@example.com";
    private final String validReservationId = "res-123";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new GetFeedbacksByReservationHandler(objectMapper, feedbackService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /feedbacks/reservations/{id}")
    void path_ShouldReturnPath() {
        assertEquals("/feedbacks/reservations/{id}", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and list of feedbacks on valid request")
    void handle_ShouldReturn200_WithValidInputs() throws ItemNotFoundException {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validReservationId);

        // Mocking an empty list of feedback for simplicity
        List<FeedbackInformation> expectedFeedbacks = List.of();
        when(feedbackService.getFeedbacksByReservationId(validReservationId, validEmail))
                .thenReturn(expectedFeedbacks);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(200, response.getStatusCode());
            verify(feedbackService, times(1)).getFeedbacksByReservationId(validReservationId, validEmail);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when userEmail is null or empty")
    void handle_ShouldReturn401_WhenUserEmailIsEmpty() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(""); // Empty email

            APIGatewayProxyResponseEvent response = handler.handle(request, context, Map.of("id", validReservationId));

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when reservationId is missing from pathParams")
    void handle_ShouldReturn400_WhenReservationIdIsMissing() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> emptyPathParams = Collections.emptyMap();

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, emptyPathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("reservationId is missing in path parameters"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when reservationId is blank")
    void handle_ShouldReturn400_WhenReservationIdIsBlank() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", "   "); // Blank ID

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("reservationId is missing in path parameters"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 404 Not Found on ItemNotFoundException")
    void handle_ShouldReturn404_OnItemNotFoundException() throws ItemNotFoundException {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validReservationId);

        when(feedbackService.getFeedbacksByReservationId(validReservationId, validEmail))
                .thenThrow(new ItemNotFoundException("Reservation not found"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(404, response.getStatusCode());
            assertTrue(response.getBody().contains("Reservation not found"));
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden on AccessDeniedException")
    void handle_ShouldReturn403_OnAccessDeniedException() throws ItemNotFoundException {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validReservationId);

        when(feedbackService.getFeedbacksByReservationId(validReservationId, validEmail))
                .thenThrow(new AccessDeniedException("You cannot view this feedback"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("You cannot view this feedback"));
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized on InvalidTokenException")
    void handle_ShouldReturn401_OnInvalidTokenException() {
        request.setHeaders(Map.of("Authorization", "Bearer invalid"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Token is malformed"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Token is malformed"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on IllegalArgumentException")
    void handle_ShouldReturn400_OnIllegalArgumentException() throws ItemNotFoundException {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validReservationId);

        when(feedbackService.getFeedbacksByReservationId(validReservationId, validEmail))
                .thenThrow(new IllegalArgumentException("Invalid format for reservation ID"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid format for reservation ID"));
        }
    }
}
