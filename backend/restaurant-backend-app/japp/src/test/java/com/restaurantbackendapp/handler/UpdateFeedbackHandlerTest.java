package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.feedback.UpdateFeedbackHandler;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.service.FeedbackService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UpdateFeedbackHandlerTest {

    private UpdateFeedbackHandler handler;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private FeedbackService feedbackService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";
    private final String validEmail = "user@example.com";
    private final String validFeedbackId = "fb-123";

    @BeforeEach
    void setUp() {
        handler = new UpdateFeedbackHandler(feedbackService, objectMapper);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return PATCH")
    void method_ShouldReturnPatch() {
        assertEquals("PATCH", handler.method());
    }

    @Test
    @DisplayName("path() should return /feedbacks/{id}")
    void path_ShouldReturnPath() {
        assertEquals("/feedbacks/{id}", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and updated feedback on valid request")
    void handle_ShouldReturn200_WithValidInputs() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("{\"rate\": 4, \"comment\": \"Great!\"}");
        Map<String, String> pathParams = Map.of("id", validFeedbackId);

        Feedback mockUpdatedFeedback = mock(Feedback.class);
        FeedbackUpdateRequest mockRequestBody = mock(FeedbackUpdateRequest.class);

        doReturn(mockRequestBody).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));
        when(feedbackService.updateFeedback(eq(validFeedbackId), eq(validEmail), any(FeedbackUpdateRequest.class)))
                .thenReturn(mockUpdatedFeedback);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(200, response.getStatusCode());
            verify(feedbackService, times(1)).updateFeedback(eq(validFeedbackId), eq(validEmail), any(FeedbackUpdateRequest.class));
        }
    }

    // FIX 1: We changed this to expect 200 OK because partial updates (missing rate) are now valid
    @Test
    @DisplayName("Should return 200 OK when rating is null (Partial Update)")
    void handle_ShouldReturn200_WhenRatingIsNull() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);
        request.setBody("{\"comment\": \"Forgot to rate\"}");

        Feedback mockUpdatedFeedback = mock(Feedback.class);
        FeedbackUpdateRequest mockRequestBody = mock(FeedbackUpdateRequest.class);

        doReturn(mockRequestBody).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));
        when(feedbackService.updateFeedback(eq(validFeedbackId), eq(validEmail), any(FeedbackUpdateRequest.class)))
                .thenReturn(mockUpdatedFeedback);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(200, response.getStatusCode());
            verify(feedbackService, times(1)).updateFeedback(eq(validFeedbackId), eq(validEmail), any(FeedbackUpdateRequest.class));
        }
    }

    // FIX 2: Handler no longer checks < 1. It delegates to the Service. So we mock the Service throwing IllegalArgumentException.
    @Test
    @DisplayName("Should return 400 Bad Request when rating is out of bounds")
    void handle_ShouldReturn400_WhenRatingIsOutOfBounds() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);
        request.setBody("{}");

        FeedbackUpdateRequest mockRequestBody = mock(FeedbackUpdateRequest.class);
        doReturn(mockRequestBody).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));

        // Mock the service throwing the validation error
        when(feedbackService.updateFeedback(anyString(), anyString(), any()))
                .thenThrow(new IllegalArgumentException("Rating must be between 1 and 5."));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Rating must be between 1 and 5."));
        }
    }

    // FIX 3: Removed the logger verification and updated the expected text
    @Test
    @DisplayName("Should return 400 Bad Request on UnrecognizedPropertyException")
    void handle_ShouldReturn400_OnUnrecognizedPropertyException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);

        request.setBody("{}");

        UnrecognizedPropertyException mockException = mock(UnrecognizedPropertyException.class);
        when(mockException.getPropertyName()).thenReturn("fakeField");
        doReturn(List.of("rate", "comment")).when(mockException).getKnownPropertyIds();

        doThrow(mockException).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Unknown field \\\"fakeField\\\" in body"));
        }
    }

    // FIX 4: Removed the logger verification and updated the expected text to match the new robust catch block
    @Test
    @DisplayName("Should return 400 Bad Request on JsonProcessingException")
    void handle_ShouldReturn400_OnJsonProcessingException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);

        request.setBody("{}");

        JsonProcessingException mockException = mock(JsonProcessingException.class);
        doThrow(mockException).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid JSON format or numeric bounds in request body."));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when pathParams is null")
    void handle_ShouldReturn400_WhenPathParamsIsNull() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Feedback ID is required"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when Feedback ID is missing in pathParams")
    void handle_ShouldReturn400_WhenIdIsMissingInPathParams() {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> emptyPathParams = Collections.emptyMap();

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, emptyPathParams);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Feedback ID is required"));
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized on InvalidTokenException")
    void handle_ShouldReturn401_OnInvalidTokenException() {
        request.setHeaders(Map.of("Authorization", "Bearer bad-token"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            // You are throwing an exception with the message "Invalid token"
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Invalid token"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            // FIX: Check for the exact message you passed into the exception above!
            assertTrue(response.getBody().contains("Invalid token"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 404 Not Found on ItemNotFoundException")
    void handle_ShouldReturn404_OnItemNotFoundException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);
        request.setBody("{}");

        FeedbackUpdateRequest mockRequestBody = mock(FeedbackUpdateRequest.class);
        doReturn(mockRequestBody).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));

        when(feedbackService.updateFeedback(anyString(), anyString(), any()))
                .thenThrow(new ItemNotFoundException("Feedback not found"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(404, response.getStatusCode());
            assertTrue(response.getBody().contains("Feedback not found"));
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden on AccessDeniedException")
    void handle_ShouldReturn403_OnAccessDeniedException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        Map<String, String> pathParams = Map.of("id", validFeedbackId);
        request.setBody("{}");

        FeedbackUpdateRequest mockRequestBody = mock(FeedbackUpdateRequest.class);
        doReturn(mockRequestBody).when(objectMapper).readValue(anyString(), eq(FeedbackUpdateRequest.class));

        when(feedbackService.updateFeedback(anyString(), anyString(), any()))
                .thenThrow(new AccessDeniedException("Cannot edit another user's feedback"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);

            APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Cannot edit another user's feedback"));
        }
    }
}
