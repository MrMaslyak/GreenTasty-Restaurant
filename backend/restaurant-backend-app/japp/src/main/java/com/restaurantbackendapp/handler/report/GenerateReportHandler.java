package com.restaurantbackendapp.handler.report;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.GenerateReportRequest;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.service.MenuService;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.util.JWTUtil;

import javax.inject.Inject;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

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
        try {

            String token = JWTUtil.extractToken(request);
            String role = JWTUtil.extractRole(token, objectMapper);

            if (!UserRole.ADMIN.toString().equalsIgnoreCase(role)) {
                return createSimpleResponse(403, Map.of("message",
                        "Forbidden: Only ADMIN can access this endpoint."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            // Parse request body
            String body = request.getBody();
            if (body == null || body.isBlank()) {
                return createSimpleResponse(400, Map.of("message", "Request body is required."), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            GenerateReportRequest reportRequest = objectMapper.readValue(body, GenerateReportRequest.class);

            String locationId = reportRequest.getLocationId();
            String startDateStr = reportRequest.getStartDate();
            String endDateStr = reportRequest.getEndDate();
            String reportType = reportRequest.getReportType();

            // Validate required fields
            if (locationId == null || locationId.isBlank()) {
                return createSimpleResponse(400, Map.of("message", "Missing required field: locationId"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            if (startDateStr == null || startDateStr.isBlank()) {
                return createSimpleResponse(400, Map.of("message", "Missing required field: startDate"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            if (endDateStr == null || endDateStr.isBlank()) {
                return createSimpleResponse(400, Map.of("message", "Missing required field: endDate"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }
            if (reportType == null || reportType.isBlank()) {
                return createSimpleResponse(400, Map.of("message", "Missing required field: reportType"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            LocalDateTime startDate = LocalDateTime.parse(startDateStr);
            LocalDateTime endDate = LocalDateTime.parse(endDateStr);
            if (!endDate.isAfter(startDate)) {
                return createSimpleResponse(400, Map.of("message", "endDate must be after startDate"), objectMapper, HttpHeaders.DEFAULT_CORS);
            }

            // Get data for tables
            List<?> reportData = reportService.getFilteredReportData(locationId, startDate, endDate, reportType);

            // Generate Excel and upload S3
            String reportUrl = reportService.generateWeeklyReportForDate(endDate);

            return createSimpleResponse(200, Map.of(
                    "report", reportData,
                    "reportUrl", reportUrl
            ), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", "Unauthorized: " + e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        } catch (IllegalArgumentException | JsonProcessingException e) {
            return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HttpHeaders.DEFAULT_CORS);
        }
    }
}
