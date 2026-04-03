package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.handler.report.GenerateReportHandler;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import com.restaurantbackendapp.util.JWTUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GenerateReportHandlerTest {

    private GenerateReportHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private ReportService reportService;

    @Mock
    private Context context;

    @Mock
    private SesService sesService;

    @Mock
    private S3Service s3Service;

    private APIGatewayProxyRequestEvent request;
    private final String validToken = "Bearer valid.token.here";

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(new LambdaLogger() {
            @Override
            public void log(String message) {
                System.out.println("LAMBDA LOG: " + message);
            }
            @Override
            public void log(byte[] message) {}
        });
        objectMapper = new ObjectMapper();
        handler = new GenerateReportHandler(objectMapper, reportService, sesService, s3Service);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return POST")
    void method_ShouldReturnPost() {
        assertEquals("POST", handler.method());
    }

    @Test
    @DisplayName("path() should return /report")
    void path_ShouldReturnReport() {
        assertEquals("/report", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and generate report with specific format and full dates")
    void handle_ShouldReturn200_WithValidInputs() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("""
                {
                  "locationId": "loc-1",
                  "startDate": "2026-05-01T10:00:00",
                  "endDate": "2026-05-15T18:00:00",
                  "exportFormat": "PDF"
                }
                """);

        when(reportService.generateCustomReport(
                eq("loc-1"),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq("PDF")
        )).thenReturn("https://s3.bucket/report.pdf");

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("https://s3.bucket/report.pdf"));

            verify(reportService).generateCustomReport(
                    eq("loc-1"),
                    eq(LocalDateTime.of(2026, 5, 1, 10, 0, 0)),
                    eq(LocalDateTime.of(2026, 5, 15, 18, 0, 0)),
                    eq("PDF")
            );
        }
    }

    @Test
    @DisplayName("Should return 200 OK, default to EXCEL format, and append times for 10-char dates")
    void handle_ShouldReturn200_DefaultToExcelAndAppendTimes() {
        request.setHeaders(Map.of("Authorization", validToken));
        // Missing exportFormat, exactly 10-character dates
        request.setBody("""
                {
                  "locationId": "loc-2",
                  "startDate": "2026-06-01",
                  "endDate": "2026-06-30"
                }
                """);

        when(reportService.generateCustomReport(any(), any(), any(), any()))
                .thenReturn("https://s3.bucket/report.xlsx");

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(200, response.getStatusCode());
            assertTrue(response.getBody().contains("reportUrl"));

            // Verify EXCEL was used as default, and times were appended
            verify(reportService).generateCustomReport(
                    eq("loc-2"),
                    eq(LocalDateTime.of(2026, 6, 1, 0, 0, 0)),
                    eq(LocalDateTime.of(2026, 6, 30, 23, 59, 59)),
                    eq("EXCEL")
            );
        }
    }

    @Test
    @DisplayName("Should return 403 Forbidden when user is not ADMIN")
    void handle_ShouldReturn403_WhenUserIsNotAdmin() {
        request.setHeaders(Map.of("Authorization", validToken));

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("MANAGER");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(403, response.getStatusCode());
            assertTrue(response.getBody().contains("Only ADMIN can access this endpoint"));
            verifyNoInteractions(reportService);
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when body is null")
    void handle_ShouldReturn400_WhenBodyIsNull() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody(null);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Request body is required"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when JSON is invalid")
    void handle_ShouldReturn400_WhenJsonIsInvalid() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("{ invalid-json ");

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Bad Request"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when startDate is missing")
    void handle_ShouldReturn400_WhenStartDateIsMissing() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("""
                {
                  "endDate": "2026-05-15"
                }
                """);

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
        request.setBody("""
                {
                  "startDate": "2026-05-01",
                  "endDate": "   "
                }
                """);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Missing required field: endDate"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when exportFormat is invalid")
    void handle_ShouldReturn400_WhenExportFormatIsInvalid() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("""
                {
                  "startDate": "2026-05-01",
                  "endDate": "2026-05-15",
                  "exportFormat": "WORD_DOC"
                }
                """);

        try (MockedStatic<JWTUtil> jwtUtil = mockStatic(JWTUtil.class)) {
            jwtUtil.when(() -> JWTUtil.extractToken(request)).thenReturn(validToken);
            jwtUtil.when(() -> JWTUtil.extractRole(validToken, objectMapper)).thenReturn("ADMIN");

            APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

            assertEquals(400, response.getStatusCode());
            assertTrue(response.getBody().contains("Invalid exportFormat. Allowed values: EXCEL, PDF, CSV"));
        }
    }

    @Test
    @DisplayName("Should return 400 Bad Request when endDate is before startDate")
    void handle_ShouldReturn400_WhenEndDateIsBeforeStartDate() {
        request.setHeaders(Map.of("Authorization", validToken));
        request.setBody("""
                {
                  "startDate": "2026-05-15",
                  "endDate": "2026-05-01"
                }
                """);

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
}
