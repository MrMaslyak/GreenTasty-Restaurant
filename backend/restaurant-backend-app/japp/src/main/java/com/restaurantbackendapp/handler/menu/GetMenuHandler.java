package com.restaurantbackendapp.handler.menu;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.MenuService;

import javax.inject.Inject;
import java.nio.file.AccessDeniedException;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetMenuHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final MenuService menuService;

    @Inject
    public GetMenuHandler(ObjectMapper objectMapper, MenuService menuService) {
        this.objectMapper = objectMapper;
        this.menuService = menuService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/main/menu";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) throws AccessDeniedException, ItemNotFoundException {
        try {
            Map<String, String> queryParams = request.getQueryStringParameters();
            String dishType = queryParams != null ? queryParams.get("dishType") : null;
            String sort = queryParams != null ? queryParams.get("sort") : null;

            List<MenuItemsResponse> dishes = menuService.getMenu(dishType, sort);
            return createSimpleResponse(200, Map.of("dishes", dishes), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (IllegalArgumentException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}