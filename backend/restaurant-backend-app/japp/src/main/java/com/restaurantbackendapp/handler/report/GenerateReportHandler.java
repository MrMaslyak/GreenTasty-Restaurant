package com.restaurantbackendapp.handler.report;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.MenuService;
import com.restaurantbackendapp.service.ReportService;

import javax.inject.Inject;
import java.util.Map;

public class GenerateReportHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final ReportService reportService;

    @Inject
    public GenerateReportHandler(ObjectMapper objectMapper, ReportService reportService) {
        this.objectMapper = objectMapper;
        this.reportService = reportService;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/reporting";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
return null;
    }
}
