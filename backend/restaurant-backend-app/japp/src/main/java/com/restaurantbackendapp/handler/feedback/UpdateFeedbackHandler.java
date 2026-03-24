package com.restaurantbackendapp.handler.feedback;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.FeedbackService;

import javax.inject.Inject;
import java.nio.file.AccessDeniedException;
import java.util.Map;

public class UpdateFeedbackHandler implements RouteHandler {
    private final FeedbackService feedbackService;

    @Override
    public String method() {
        return "PATCH";
    }

    @Override
    public String path() {
        return "/feedbacks/{feedbackId}";
    }

    @Inject
    public UpdateFeedbackHandler(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }


    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) throws AccessDeniedException, ItemNotFoundException {
        return null;
    }
}
