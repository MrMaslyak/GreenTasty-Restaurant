package com.restaurantbackendapp.handler.feedbacks;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.FeedbackClientRequest;
import com.restaurantbackendapp.model.request.ReservationClientRequest;
import com.restaurantbackendapp.model.response.CreateFeedbackResponse;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.FeedbackService;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class CreateFeedbackHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final FeedbackService feedbackService;

    @Inject
    public CreateFeedbackHandler(
            ObjectMapper objectMapper,
            FeedbackService feedbackService) {
        this.objectMapper = objectMapper;
        this.feedbackService = feedbackService;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/feedbacks";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String customerId = extractCustomerId(request);
            String role = JWTUtil.extractRole(JWTUtil.extractToken(request), objectMapper);
            if (customerId == null || customerId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper,  HttpHeaders.DEFAULT_CORS);
            }
            if (!UserRole.CUSTOMER.toString().equalsIgnoreCase(role)) {
                return createSimpleResponse(403, Map.of("message",
                        "Forbidden: Only customer can access this endpoint."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }


            FeedbackClientRequest req = objectMapper.readValue(request.getBody(), FeedbackClientRequest.class);
            CreateFeedbackResponse response = feedbackService.createFeedbackByCustomer(customerId, req);

            return createSimpleResponse(200, response, objectMapper,  HttpHeaders.DEFAULT_CORS);

        } catch (UnrecognizedPropertyException e){
            String unknownField = e.getPropertyName();
            String userMessage = String.format(
                    "Unknown field \"%s\" in the query. Allowed fields: %s.",
                    unknownField,
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("ERROR: " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper,  HttpHeaders.DEFAULT_CORS);
        }catch (InvalidFormatException e) {
            return createSimpleResponse(400,
                    Map.of("message", "Invalid value for field: " + e.getPath().get(0).getFieldName()),
                    objectMapper, HttpHeaders.DEFAULT_CORS);
        }
        catch (InvalidTokenException e) {
            return createSimpleResponse(401,
                    Map.of("message", e.getMessage()), objectMapper,  HttpHeaders.DEFAULT_CORS);
        } catch (JsonProcessingException e) {
            context.getLogger().log("Sign-out error: " + e.getMessage());
            throw new RuntimeException(e);
        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400,
                    Map.of("message", e.getMessage()), objectMapper,  HttpHeaders.DEFAULT_CORS);
        } catch (IllegalStateException e) {
            return createSimpleResponse(409, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }

    private String extractCustomerId(APIGatewayProxyRequestEvent request) {
        String token = JWTUtil.extractToken(request);
        return JWTUtil.extractEmail(token, objectMapper);
    }
}

