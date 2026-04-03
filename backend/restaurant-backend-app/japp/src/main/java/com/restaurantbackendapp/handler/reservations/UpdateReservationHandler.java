package com.restaurantbackendapp.handler.reservations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class UpdateReservationHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final ReservationService reservationService;
    private final ReservationSchedulerService reservationSchedulerService;

    @Inject
    public UpdateReservationHandler(
            ObjectMapper objectMapper,
            ReservationService reservationService,
            ReservationSchedulerService reservationSchedulerService) {
        this.objectMapper = objectMapper;
        this.reservationService = reservationService;
        this.reservationSchedulerService = reservationSchedulerService;
    }

    @Override
    public String method() {
        return "PATCH";
    }

    @Override
    public String path() {
        return "/reservations/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String callerId = extractCallerId(request);
            if (callerId == null || callerId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            if (pathParams == null || pathParams.get("id") == null || pathParams.get("id").isBlank()) {
                return createSimpleResponse(400,
                        Map.of("message", "Reservation ID is required"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            String role = JWTUtil.extractRole(JWTUtil.extractToken(request), objectMapper);
            if (role == null || role.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            Class<? extends UpdateFields> fieldsClass = UserRole.WAITER.toString().equalsIgnoreCase(role)
                    ? UpdateFieldsWaiter.class
                    : UpdateFieldsCustomer.class;

            UpdateFields fields = objectMapper.readValue(request.getBody(), fieldsClass);
            UpdateReservationResponse response = reservationService.updateReservation(pathParams.get("id"), callerId, fields);
            // Extract the calculated timeTo from the response time format "HH:mm-HH:mm"
            String[] timeRange = response.time().split("-");
            if (timeRange.length == 2) {
                reservationSchedulerService.scheduleReservationLifecycle(
                        response.reservationId(),
                        response.date(),
                        timeRange[0],
                        timeRange[1]
                );
            }
            return createSimpleResponse(200,
                    response,
                    objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (InvalidFormatException e) {
            // FIX: This catches letters in number fields (like "tableNumber": "f")
            String fieldName = e.getPath().isEmpty() ? "field" : e.getPath().get(0).getFieldName();
            return createSimpleResponse(400, Map.of("message", "Invalid data format for field: " + fieldName), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (UnrecognizedPropertyException e) {
            // FIX: Catches date or timeTo if the user tries to sneak them in
            String unknownField = e.getPropertyName();
            String userMessage = String.format("Unknown field \"%s\" in the body. Allowed fields: %s.",
                    unknownField, String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList()));
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (JsonProcessingException e) {
            // FIX: Returns 400 instead of throwing RuntimeException (500)
            return createSimpleResponse(400, Map.of("message", "Invalid JSON format in request body."), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (AccessDeniedException e) {
            return createSimpleResponse(403, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalStateException e) {
            return createSimpleResponse(409, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (Exception e) {
            context.getLogger().log("CRITICAL ERROR: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private String extractCallerId(APIGatewayProxyRequestEvent request) {
        Map<String, Object> authorizer = request.getRequestContext().getAuthorizer();
        if (authorizer.containsKey("claims")) {
            return ((Map<String, String>) authorizer.get("claims")).get("email");
        }
        Object sub = authorizer.get("sub");
        return sub != null ? sub.toString() : null;
    }

    // ── inner record ───────────────────────────────────────────────────────────

    public interface UpdateFields {
        String guestsNumber();

        String timeFrom();

        String date();

        String timeTo();
    }

    public record UpdateFieldsCustomer(String guestsNumber,
                                       String timeFrom, String timeTo, String date) implements UpdateFields {
    }

    public record UpdateFieldsWaiter(String guestsNumber,
                                     String timeFrom,
                                     Integer tableNumber, String locationId, String timeTo, String date) implements UpdateFields {
    }
}