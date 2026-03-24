package com.restaurantbackendapp.handler.feedback;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.FeedbackService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetFeedbacksByReservationHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final FeedbackService feedbackService;

    @Inject
    public GetFeedbacksByReservationHandler(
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
        return "/feedbacks/reservations/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String userEmail = JWTUtil.extractEmail(token, objectMapper);

            if (userEmail == null || userEmail.isEmpty()) {
                return createSimpleResponse(401, Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            String reservationId = pathParams.get("id");
            if (reservationId == null || reservationId.trim().isEmpty()) {
                return createSimpleResponse(400, Map.of("message", "reservationId is missing in path parameters"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            List<FeedbackInformation> responseBody = feedbackService.getFeedbacksByReservationId(reservationId, userEmail);

            return createSimpleResponse(200, responseBody, objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (AccessDeniedException e) {
            return createSimpleResponse(403, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}