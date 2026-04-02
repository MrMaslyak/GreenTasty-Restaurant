package com.restaurantbackendapp.handler.reservations;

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
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.ReservationWaiterRequest;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;

import javax.inject.Inject;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class CreateWaiterReservationHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final ReservationService reservationService;
    private final ReservationSchedulerService reservationSchedulerService;


    @Inject
    public CreateWaiterReservationHandler(
            ObjectMapper objectMapper,
            ReservationService reservationService,
            ReservationSchedulerService reservationSchedulerService) {
        this.objectMapper = objectMapper;
        this.reservationService = reservationService;
        this.reservationSchedulerService = reservationSchedulerService;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/bookings/waiter";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String userId = extractCustomerId(request);
            String role = JWTUtil.extractRole(JWTUtil.extractToken(request), objectMapper);

            if (userId == null || userId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            if (!UserRole.WAITER.toString().equalsIgnoreCase(role)) {
                return createSimpleResponse(403, Map.of("message", "Forbidden: Only staff can access this endpoint."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            ReservationWaiterRequest req = objectMapper.readValue(request.getBody(), ReservationWaiterRequest.class);
            CreateReservationResponse response = reservationService.createReservationByWaiter(req);
            reservationSchedulerService.scheduleReservationLifecycle(
                    response.reservationId(),
                    req.date,
                    req.timeFrom,
                    req.timeTo
            );

            return createSimpleResponse(200, response, objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (InvalidFormatException e) {
            // Catches invalid Enum values like "CUSTOMERf"
            String fieldName = e.getPath().isEmpty() ? "field" : e.getPath().get(0).getFieldName();
            String message = String.format("Invalid value for '%s'. Accepted values are: %s",
                    fieldName, java.util.Arrays.toString(e.getTargetType().getEnumConstants()));
            return createSimpleResponse(400, Map.of("message", message), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (UnrecognizedPropertyException e) {
            // Catches fields that don't exist in the Java class
            String userMessage = String.format("Unknown field \"%s\". Allowed fields: %s.",
                    e.getPropertyName(), String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList()));
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (JsonProcessingException | IllegalArgumentException e) {
            // Catches malformed JSON or manual business logic validations
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (AccessDeniedException | InvalidTokenException e) {
            int status = (e instanceof AccessDeniedException) ? 403 : 401;
            return createSimpleResponse(status, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalStateException e) {
            // Usually for booking conflicts (409 Conflict)
            return createSimpleResponse(409, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (Exception e) {
            // Ultimate safety net to prevent 500s without logs
            context.getLogger().log("CRITICAL ERROR: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }

    private String extractCustomerId(APIGatewayProxyRequestEvent request) {
        String token = JWTUtil.extractToken(request);
        return JWTUtil.extractEmail(token, objectMapper);
    }
}
