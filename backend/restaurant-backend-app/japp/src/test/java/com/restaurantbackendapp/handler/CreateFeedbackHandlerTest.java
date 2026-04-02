package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.feedbacks.CreateFeedbackHandler;
import com.restaurantbackendapp.model.request.FeedbackClientRequest;
import com.restaurantbackendapp.model.response.CreateFeedbackResponse;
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


import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateFeedbackHandlerTest {

    private CreateFeedbackHandler handler;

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
    private final String validEmail = "customer@example.com";

    @BeforeEach
    void setUp() {
        handler = new CreateFeedbackHandler(objectMapper, feedbackService);
        request = new APIGatewayProxyRequestEvent();
        request.setBody("{}"); // Set default body
    }

    @Test
    @DisplayName("method() should return POST")
    void method_ShouldReturnPost() {
        assertEquals("POST", handler.method());
    }

    @Test
    @DisplayName("path() should return /feedbacks")
    void path_ShouldReturnPath() {
        assertEquals("/feedbacks", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and create feedback for valid CUSTOMER")
    void handle_ShouldReturn200_WithValidInputs() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));

        FeedbackClientRequest mockRequest = mock(FeedbackClientRequest.class);
        CreateFeedbackResponse mockResponse = mock(CreateFeedbackResponse.class);

        doReturn(mockRequest).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));
        when(feedbackService.createFeedbackByCustomer(validEmail, mockRequest)).thenReturn(mockResponse);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            verify(feedbackService, times(1)).createFeedbackByCustomer(validEmail, mockRequest);
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when customerId (email) is empty")
    void handle_ShouldReturn401_WhenCustomerIdIsEmpty() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(""); // Empty email
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized"));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden when user is not a CUSTOMER")
    void handle_ShouldReturn403_WhenUserIsNotCustomer() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER"); // Invalid role

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Forbidden: Only customer can access this endpoint."));
            verifyNoInteractions(feedbackService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on UnrecognizedPropertyException")
    void handle_ShouldReturn400_OnUnrecognizedPropertyException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));
        when(context.getLogger()).thenReturn(logger);

        UnrecognizedPropertyException mockException = mock(UnrecognizedPropertyException.class);
        when(mockException.getPropertyName()).thenReturn("fakeField");
        doReturn(List.of("rating", "comment")).when(mockException).getKnownPropertyIds();
        when(mockException.getMessage()).thenReturn("Unrecognized property exception message");

        doThrow(mockException).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Unknown field \\\"fakeField\\\" in the query"));
            verify(logger, times(1)).log(contains("ERROR: "));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on InvalidFormatException")
    void handle_ShouldReturn400_OnInvalidFormatException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));

        InvalidFormatException mockException = mock(InvalidFormatException.class);
        JsonMappingException.Reference reference = new JsonMappingException.Reference(null, "rating");
        when(mockException.getPath()).thenReturn(List.of(reference));

        doThrow(mockException).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            // FIX: Updated string to match the new message in the handler
            assertTrue(response.getBody().contains("Invalid data format for field: rating"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on generic JsonProcessingException")
    void handle_ShouldReturn400_OnGenericJsonProcessingException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));

        JsonProcessingException mockException = mock(JsonProcessingException.class);

        doThrow(mockException).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            // FIX: We no longer expect a crash. We expect a normal APIGateway response.
            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid JSON format or numeric value out of bounds in request body."));
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized on InvalidTokenException")
    void handle_ShouldReturn401_OnInvalidTokenException() {
        request.setHeaders(Map.of("Authorization", "Bearer invalid"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Token expired"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Token expired"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on IllegalArgumentException")
    void handle_ShouldReturn400_OnIllegalArgumentException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));

        doReturn(mock(FeedbackClientRequest.class)).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));
        when(feedbackService.createFeedbackByCustomer(anyString(), any())).thenThrow(new IllegalArgumentException("Invalid rating"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid rating"));
        }
    }

    @Test
    @DisplayName("Should return 409 Conflict on IllegalStateException")
    void handle_ShouldReturn409_OnIllegalStateException() throws Exception {
        request.setHeaders(Map.of("Authorization", validToken));

        doReturn(mock(FeedbackClientRequest.class)).when(objectMapper).readValue(anyString(), eq(FeedbackClientRequest.class));
        when(feedbackService.createFeedbackByCustomer(anyString(), any())).thenThrow(new IllegalStateException("Feedback already exists"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractEmail(validToken, objectMapper)).thenReturn(validEmail);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("CUSTOMER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(409, response.getStatusCode());
            assertTrue(response.getBody().contains("Feedback already exists"));
        }
    }
}
