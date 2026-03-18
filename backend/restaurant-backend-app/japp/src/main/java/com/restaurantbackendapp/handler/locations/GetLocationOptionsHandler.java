package com.restaurantbackendapp.handler.locations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.LocationService;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetLocationOptionsHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final LocationService locationService;

    @Inject
    public GetLocationOptionsHandler(
            ObjectMapper objectMapper,
            LocationService locationService
    ) {
        this.objectMapper = objectMapper;
        this.locationService = locationService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations/select-options";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        List<LocationBriefResponse> locations = locationService.getLocationOptions();

        return createSimpleResponse(200, Map.of("locations", locations), objectMapper, HttpHeaders.DEFAULT_CORS);
    }
}