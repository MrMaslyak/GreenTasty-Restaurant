package com.restaurantbackendapp.handler.locations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.FeedbackService;
import software.amazon.awssdk.services.dynamodb.model.*;
import javax.inject.Inject;
import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import java.util.List;
import java.util.Map;

public class GetLocationFeedbacksHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final FeedbackService feedbackService;

    @Inject
    public GetLocationFeedbacksHandler(
            ObjectMapper objectMapper,
            FeedbackService feedbackService
    ) {
        this.objectMapper = objectMapper;
        this.feedbackService = feedbackService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations/{id}/feedbacks";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String locationId = pathParams.get("id");
            Map<String, String> queryParams = request.getQueryStringParameters();

            Map<String, List<String>> multiValueParams = request.getMultiValueQueryStringParameters();
            List<String> sortParams = (multiValueParams != null) ? multiValueParams.get("sort") : null;

            PageFeedbackListResponse responseBody = feedbackService.getFeedbacks(locationId, queryParams, sortParams);

            return createSimpleResponse(200, responseBody, objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}