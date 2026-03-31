package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.report.GetReportHandler;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetReportHandlerTest {

    private GetReportHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private ReportService reportService;

    @Mock
    private Context context;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";

    @BeforeEach
    void setUp() {
        // Using a real ObjectMapper handles the JSON string conversions in createSimpleResponse easily
        objectMapper = new ObjectMapper();
        handler = new GetReportHandler(objectMapper, reportService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("Should return 200 OK with report data on valid request")
    void handle_ShouldReturn200_WhenRequestIsValid() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "startDate", "2026-01-01",
                "endDate", "2026-01-31",
                "reportType", "STAFF_PERFORMANCE"
        ));

        List<String> mockReportData = List.of("ReportItem1", "ReportItem2");

        doReturn(mockReportData).when(reportService).getFilteredReportData(
                eq("loc-1"),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("STAFF_PERFORMANCE")
        );

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("ReportItem1"));
            verify(reportService, times(1)).getFilteredReportData(any(), any(), any(), any());
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden when user is not ADMIN")
    void handle_ShouldReturn403_WhenUserIsNotAdmin() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("WAITER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Only ADMIN can access this endpoint"));
            verifyNoInteractions(reportService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when query parameters are missing")
    void handle_ShouldReturn400_WhenQueryParamsAreNull() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(null);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Query parameters are required"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when required date fields are missing")
    void handle_ShouldReturn400_WhenRequiredFieldsAreMissing() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                // Missing startDate
                "endDate", "2026-01-31",
                "reportType", "STAFF_PERFORMANCE"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: startDate"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request for invalid reportType")
    void handle_ShouldReturn400_WhenReportTypeIsInvalid() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "startDate", "2026-01-01",
                "endDate", "2026-01-31",
                "reportType", "INVALID_TYPE"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid reportType"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when endDate is before startDate")
    void handle_ShouldReturn400_WhenEndDateIsBeforeStartDate() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "startDate", "2026-02-01",
                "endDate", "2026-01-01", // End date is before start date
                "reportType", "LOCATION_COMPARISON"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("endDate must be after startDate"));
        }
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when token is invalid")
    void handle_ShouldReturn401_WhenTokenIsInvalid() {
        request.setHeaders(Map.of("Authorization", "Bearer invalid-token"));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenThrow(new InvalidTokenException("Token expired"));

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(401, response.getStatusCode());
            assertTrue(response.getBody().contains("Unauthorized: Token expired"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request on invalid date format parsing")
    void handle_ShouldReturn400_WhenDateCannotBeParsed() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "startDate", "not-a-date",
                "endDate", "2026-01-01",
                "reportType", "LOCATION_COMPARISON"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            // Triggering the DateTimeParseException catch block
            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Bad Request:"));
        }
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /report")
    void path_ShouldReturnReport() {
        assertEquals("/report", handler.path());
    }

    @Test
    @DisplayName("Should return 400 Bad Request when startDate is blank")
    void handle_ShouldReturn400_WhenStartDateIsBlank() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "startDate", "   ", // Blank string
                "endDate", "2026-05-15T15:45:00",
                "reportType", "STAFF_PERFORMANCE"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: startDate"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when endDate is blank")
    void handle_ShouldReturn400_WhenEndDateIsBlank() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "startDate", "2026-05-01T10:30:00",
                "endDate", "   ", // Blank string
                "reportType", "STAFF_PERFORMANCE"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: endDate"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when reportType is blank")
    void handle_ShouldReturn400_WhenReportTypeIsBlank() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "startDate", "2026-05-01T10:30:00",
                "endDate", "2026-05-15T15:45:00",
                "reportType", "   " // Blank string
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: reportType"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when reportType is missing (null)")
    void handle_ShouldReturn400_WhenReportTypeIsMissing() {
        request.setHeaders(Map.of("Authorization", validToken));
        // We omit 'reportType' entirely to simulate a missing query parameter
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "startDate", "2026-05-01T10:30:00",
                "endDate", "2026-05-15T15:45:00"
        ));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: reportType"));
        }
    }
}
