package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.feedback.UpdateFeedbackHandler;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.service.FeedbackService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UpdateFeedbackHandlerTest {

    private static final String FEEDBACK_ID = "fb-1";
    private static final String USER_EMAIL = "customer@example.com";
    private static final String VALID_BODY = "{\"comment\":\"Updated comment\",\"rating\":4}";

    @Mock
    private FeedbackService feedbackService;

    @Mock
    private Context context;

    private UpdateFeedbackHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        handler = new UpdateFeedbackHandler(feedbackService, objectMapper);
    }

    @Test
    void shouldReturn404WhenFeedbackNotFound() throws Exception {
        when(feedbackService.updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class)))
                .thenThrow(new ItemNotFoundException("Feedback with ID fb-1 not found."));

        APIGatewayProxyResponseEvent response = handler.handle(validRequest(), context, pathParams());

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Feedback with ID fb-1 not found."));
        verify(feedbackService).updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class));
    }

    @Test
    void shouldReturn403WhenFeedbackBelongsToAnotherCustomer() throws Exception {
        when(feedbackService.updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class)))
                .thenThrow(new AccessDeniedException("Cannot modify another user's feedback."));

        APIGatewayProxyResponseEvent response = handler.handle(validRequest(), context, pathParams());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Cannot modify another user's feedback."));
        verify(feedbackService).updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class));
    }

    @Test
    void shouldReturn403WhenFeedbackIsAnonymous() throws Exception {
        when(feedbackService.updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class)))
                .thenThrow(new AccessDeniedException("Cannot modify anonymous feedback."));

        APIGatewayProxyResponseEvent response = handler.handle(validRequest(), context, pathParams());

        assertEquals(403, response.getStatusCode());
        assertTrue(response.getBody().contains("Cannot modify anonymous feedback."));
        verify(feedbackService).updateFeedback(eq(FEEDBACK_ID), eq(USER_EMAIL), any(FeedbackUpdateRequest.class));
    }

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of());
        request.setBody(VALID_BODY);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void shouldReturn401WhenTokenIsInvalid() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer malformed-token"));
        request.setBody(VALID_BODY);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams());

        assertEquals(401, response.getStatusCode());
        assertTrue(response.getBody().contains("Unauthorized"));
        verifyNoInteractions(feedbackService);
    }

    private static APIGatewayProxyRequestEvent validRequest() {
        var request = new APIGatewayProxyRequestEvent();
        request.setHeaders(Map.of("Authorization", "Bearer " + buildJwtToken()));
        request.setBody(VALID_BODY);
        return request;
    }

    private static String buildJwtToken() {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"email\":\"" + USER_EMAIL + "\"}").getBytes(StandardCharsets.UTF_8));
        return "header." + payload + ".signature";
    }

    private static Map<String, String> pathParams() {
        return Map.of("feedbackId", FEEDBACK_ID);
    }
}
