package com.restaurantbackendapp.handler.menu;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.MenuService;

import javax.inject.Inject;
import java.nio.file.AccessDeniedException;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetDishByIdHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final MenuService menuService;

    @Inject
    public GetDishByIdHandler(ObjectMapper objectMapper, MenuService menuService) {
        this.objectMapper = objectMapper;
        this.menuService = menuService;
    }
    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/main/menu/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) throws AccessDeniedException, ItemNotFoundException {
        try {
            String id = pathParams != null ? pathParams.get("id") : null;

            DishDetailedResponse dish = menuService.getDishById(id);
            return createSimpleResponse(200, dish, objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}