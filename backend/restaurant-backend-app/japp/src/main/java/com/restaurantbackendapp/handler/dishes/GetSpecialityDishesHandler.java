package com.restaurantbackendapp.handler.dishes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.DishService;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetSpecialityDishesHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DishService dishService;

    @Inject
    public GetSpecialityDishesHandler(
            ObjectMapper objectMapper,
            DishService dishService
    ) {
        this.objectMapper = objectMapper;
        this.dishService = dishService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations/{id}/speciality-dishes";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        String locationId = pathParams.get("id");

        try {
            List<DishResponse> dishes = dishService.getSpecialityDishes(locationId, context.getLogger());
            return createSimpleResponse(200, Map.of("dishes", dishes), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}