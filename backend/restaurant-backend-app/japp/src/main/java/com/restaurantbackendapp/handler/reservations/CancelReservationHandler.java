package com.restaurantbackendapp.handler.reservations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.ReservationSchedulerService;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;
import jakarta.inject.Inject;

import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class CancelReservationHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final ReservationService reservationService;
    private final ReservationSchedulerService reservationSchedulerService;


    @Inject
    public CancelReservationHandler(
            ObjectMapper objectMapper,
            ReservationService reservationService,
            ReservationSchedulerService reservationSchedulerService) {
        this.objectMapper = objectMapper;
        this.reservationService = reservationService;
        this.reservationSchedulerService = reservationSchedulerService;
    }

    @Override
    public String method() {
        return "DELETE";
    }

    @Override
    public String path() {
        return "/reservations/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request,
                                               Context context,
                                               Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String callerEmail = JWTUtil.extractEmail(token, objectMapper);

            if (pathParams == null || pathParams.get("id") == null || pathParams.get("id").isBlank()) {
                return createSimpleResponse(400,
                        Map.of("message", "Reservation ID is required"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            String reservationId = pathParams.get("id");

            Reservation updated = reservationService.cancelReservation(reservationId, callerEmail);
            reservationSchedulerService.deleteSchedule(reservationId);

            return createSimpleResponse(200, updated, objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (AccessDeniedException e) {
            return createSimpleResponse(403, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalStateException | IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
