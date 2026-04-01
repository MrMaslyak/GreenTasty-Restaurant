package com.restaurantbackendapp.handler.users;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.WaiterResponse;
import com.restaurantbackendapp.model.response.WaiterWithRateResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.StaffService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class WaiterHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final StaffService staffService;

    @Inject
    public WaiterHandler(
            ObjectMapper objectMapper, StaffService staffService
    ) {
        this.objectMapper = objectMapper;
        this.staffService = staffService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/details/waiter/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String userId = JWTUtil.extractEmail(token, objectMapper);

            if (userId == null || userId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            // DEBUG: Log the raw pathParams map and the extracted ID
            context.getLogger().log("[DEBUG] Raw pathParams: " + pathParams);
            String rawId = pathParams != null ? pathParams.get("id") : null;
            String decodedId = rawId != null ? URLDecoder.decode(rawId, StandardCharsets.UTF_8) : null;
            context.getLogger().log("[DEBUG] Extracted Waiter ID to search for: " + decodedId);

            WaiterWithRateResponse response = staffService.getWaiterById(decodedId);

            return createSimpleResponse(200, response, objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (Exception e) {
            context.getLogger().log("Error searching customers: " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal Server Error"), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
