package com.restaurantbackendapp.handler.reservations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.parser.ReservationsQueryParser;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.ReservationService;
import com.restaurantbackendapp.util.JWTUtil;
import software.amazon.awssdk.services.sts.model.ExpiredTokenException;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetReservationHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final ReservationService reservationService;


    @Inject
    public GetReservationHandler(ReservationService reservationService, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.reservationService = reservationService;

    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/reservations";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String currentEmail = JWTUtil.extractEmail(token, objectMapper);
            String roleStr = JWTUtil.extractRole(token, objectMapper);
            UserRole role = UserRole.valueOf(roleStr); // May produce IllegalArgumentException

            Map<String, String> params = request.getQueryStringParameters() == null ? Map.of() : request.getQueryStringParameters();
            ReservationsQuery query = ReservationsQueryParser.parse(params);

            List<ReservationDetailResponse> reservations = reservationService.getReservations(currentEmail, role, query);

            return createSimpleResponse(200, Map.of("reservations", reservations), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException e) {
            context.getLogger().log(e.getClass().getName() + ": " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (NullPointerException e) {
            return createSimpleResponse(400, Map.of("message", "Missing token"), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (InvalidTokenException | ExpiredTokenException e) {
            return createSimpleResponse(401, Map.of("message", "Expired or invalid token"), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (ItemNotFoundException e) {
            return createSimpleResponse(400, Map.of("message", "Table not found"), objectMapper, HttpHeaders.DEFAULT_CORS);

        }
    }
}