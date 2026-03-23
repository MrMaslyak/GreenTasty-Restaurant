package com.restaurantbackendapp.handler.users;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.TableService;
import com.restaurantbackendapp.service.UserService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class CustomerHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final UserService userService;

    @Inject
    public CustomerHandler(
            ObjectMapper objectMapper, UserService userService
    ) {
        this.objectMapper = objectMapper;
        this.userService = userService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/customers/options";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String userId = JWTUtil.extractEmail(token, objectMapper);
            String role = JWTUtil.extractRole(token, objectMapper);

            if (userId == null || userId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            if (!UserRole.WAITER.toString().equalsIgnoreCase(role) && !UserRole.ADMIN.toString().equalsIgnoreCase(role)) {
                return createSimpleResponse(403,
                        Map.of("message", "Forbidden: Only staff can access this endpoint."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            Map<String, String> queryParams = request.getQueryStringParameters();
            String searchQuery = (queryParams != null) ? queryParams.get("search") : null;

            List<CustomerSearchResponse> response = userService.searchCustomers(searchQuery);

            return createSimpleResponse(200, response, objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (InvalidTokenException e) {
            return createSimpleResponse(401,
                    Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400,
                    Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (Exception e) {
            context.getLogger().log("Error searching customers: " + e.getMessage());
            return createSimpleResponse(500,
                    Map.of("message", "Internal Server Error"), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
