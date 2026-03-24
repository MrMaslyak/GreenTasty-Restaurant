package com.restaurantbackendapp.handler.feedback;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.FeedbackService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class UpdateFeedbackHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final FeedbackService feedbackService;

    @Override
    public String method() {
        return "PATCH";
    }

    @Override
    public String path() {
        return "/feedbacks/{id}";
    }

    @Inject
    public UpdateFeedbackHandler(FeedbackService feedbackService, ObjectMapper objectMapper) {
        this.feedbackService = feedbackService;
        this.objectMapper = objectMapper;
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String userId = JWTUtil.extractEmail(token, objectMapper);

            if (pathParams == null || pathParams.get("id") == null) {
                return createSimpleResponse(400,
                        Map.of("message", "Feedback ID is required"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            String feedbackId = pathParams.get("id");

            FeedbackUpdateRequest body = objectMapper.readValue(request.getBody(), FeedbackUpdateRequest.class);
            if (body.rating() == null) {
                return createSimpleResponse(400,
                        Map.of("message", "Rating is required."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            if (body.rating() > 5 || body.rating() < 1) {
                return createSimpleResponse(400,
                        Map.of("message", "Rating must be between 1 and 5."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            Feedback updated = feedbackService.updateFeedback(feedbackId, userId, body);

            return createSimpleResponse(200, updated, objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (AccessDeniedException e) {
            return createSimpleResponse(403, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (UnrecognizedPropertyException e) {
            var fieldsMessage = String.format(
                    "Unknown field \"%s\" in body. Allowed fields: %s.",
                    e.getPropertyName(),
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("JSON body parsing error: " + e.getClass().getName() + " " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", fieldsMessage), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (JsonProcessingException e) {
            context.getLogger().log("JSON processing error: " + e.getClass().getName() + " " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Invalid body format."), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
