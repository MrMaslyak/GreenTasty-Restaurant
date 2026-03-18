package com.restaurantbackendapp.handler.tables;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.parser.TableAvailabilityQueryParser;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.TableService;
import com.restaurantbackendapp.util.DateUtils;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.DateTimeException;
import java.util.*;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import static com.restaurantbackendapp.util.RestaurantConstants.*;

public class GetAvailableTablesHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final TableService tableService;

    @Inject
    public GetAvailableTablesHandler(
            ObjectMapper objectMapper, TableService tableService
    ) {
        this.objectMapper = objectMapper;
        this.tableService = tableService;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/bookings/tables";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            Map<String, String> queryParams = request.getQueryStringParameters();
            if (queryParams == null) {
                queryParams = Map.of();
            }

            TableAvailabilityQuery query;
            try {
                query = TableAvailabilityQueryParser.parse(queryParams, WORK_START_HOUR, WORK_END_HOUR);
            } catch (IllegalArgumentException e) {
                return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            if (query.date() != null && query.from() != null && DateUtils.isDateInPast(query.date(), query.from())) {
                return createSimpleResponse(400, Map.of("message", "Date and time cannot be in the past."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            List<TableResponse> tables = tableService.getAvailableTables(query);
            return createSimpleResponse(200, Map.of("tables", tables), objectMapper, HttpHeaders.DEFAULT_CORS);

        } catch (DateTimeException e) {
            return createSimpleResponse(400, Map.of("message", "Invalid datetime format " + e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}