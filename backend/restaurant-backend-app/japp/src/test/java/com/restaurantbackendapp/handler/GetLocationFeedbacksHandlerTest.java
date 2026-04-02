package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.locations.GetLocationFeedbacksHandler;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.service.FeedbackService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetLocationFeedbacksHandler Tests")
class GetLocationFeedbacksHandlerTest {

    @Mock
    private FeedbackService feedbackService;

    @Mock
    private Context context;

    private ObjectMapper objectMapper;
    private GetLocationFeedbacksHandler handler;
    private final String TEST_LOCATION_ID = "loc-123";

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new GetLocationFeedbacksHandler(objectMapper, feedbackService);
    }

    // ========== SUCCESS CASE TESTS ==========

    @Test
    @DisplayName("Should return 200 and successful response from service")
    void testHandleSuccessfulRequest() throws ItemNotFoundException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        Map<String, String> queryParams = Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20");
        request.setQueryStringParameters(queryParams);
        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        PageFeedbackListResponse mockResponse = new PageFeedbackListResponse(
                Collections.emptyList(), 0, true, Collections.emptyList(), 0
        );

        when(feedbackService.getFeedbacks(any(), any(), any())).thenReturn(mockResponse);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("\"content\""));

        verify(feedbackService).getFeedbacks(eq(TEST_LOCATION_ID), eq(queryParams), any());
    }

    // ========== ERROR & VALIDATION TESTS ==========

    @Test
    @DisplayName("Should return 400 when service throws IllegalArgumentException")
    void testHandleIllegalArgumentException() throws ItemNotFoundException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        when(feedbackService.getFeedbacks(any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Missing or invalid 'type' query parameter"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        // Хендлер перехопив помилку і повернув HTTP 400
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Missing or invalid 'type' query parameter"));
    }

    // ========== RESPONSE HEADERS TESTS ==========

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void testResponseIncludesCorsHeaders() throws ItemNotFoundException {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        Map<String, String> pathParams = Map.of("id", TEST_LOCATION_ID);

        PageFeedbackListResponse mockResponse = new PageFeedbackListResponse(
                Collections.emptyList(), 0, true, Collections.emptyList(), 0
        );
        when(feedbackService.getFeedbacks(any(), any(), any())).thenReturn(mockResponse);

        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/{id}/feedbacks", handler.path());
    }
}