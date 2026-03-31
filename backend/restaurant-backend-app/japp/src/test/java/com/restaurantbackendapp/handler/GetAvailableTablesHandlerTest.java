package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.tables.GetAvailableTablesHandler;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.service.TableService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class GetAvailableTablesHandlerTest {
    @Mock
    private TableService tableService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private GetAvailableTablesHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        handler = new GetAvailableTablesHandler(new ObjectMapper(), tableService);
    }

    @Test
    void shouldNotCallServiceWhenInvalidParameters() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", ""));

        lenient().when(tableService.getAvailableTables(any(TableAvailabilityQuery.class)))
                .thenThrow(new IllegalStateException("This method should not be called"));

        assertDoesNotThrow(() -> handler.handle(request, context, null));
    }

    @Test
    void shouldReturn400WhenGuestsIsBlank() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", ""));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Guests parameter must be not blank."));
    }

    @Test
    void shouldReturn400WhenLocationIdIsBlank() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("locationId", ""));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid ID format for locationId."));
    }

    @Test
    void shouldReturn400WhenDateIsBlank() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("date", ""));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Date must be not blank."));
    }

    @Test
    void shouldReturn400WhenTimeIsBlank() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("time", ""));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("time must be provided and not blank."));
    }

    @Test
    void shouldReturn400WhenTimeBeforeWorkingHours() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("time", "09:00"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Start time must be after 10:00 and before 22:00."));
    }

    @Test
    void shouldReturn400WhenTimeAfterWorkingHours() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("time", "21:30"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("End time must be after 10:00 and before 22:00."));
    }

    @Test
    void shouldReturn400WhenDateAndTimeAreInThePast() {
        LocalDate pastDate = LocalDate.now().minusDays(1);

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "date", pastDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
                "time", "12:00"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Date and time cannot be in the past."));
    }

    @Test
    void shouldReturn400WhenDateFormatIsInvalid() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("date", "01-01-2026"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid datetime format"));
    }

    @Test
    void shouldReturn400WhenTimeFormatIsInvalid() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("time", "9am"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Time must be in valid HH:mm format."));
    }


    @Test
    void shouldReturn400IfGuestsAreNegative() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", "-4"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Number of guests must be a positive integer."));
    }

    @Test
    void shouldReturn400IfGuestsAreZero() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", "0"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Number of guests must be a positive integer."));
    }

    @Test
    void shouldShowAllTablesWhenDateOnlyAndNoReservationsExist() {
        String LOC_ID = "loc-1";
        LocalDate DATE = LocalDate.now();
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", LOC_ID,
                "date", DATE.toString()
        ));
        TableAvailabilityQuery query = new TableAvailabilityQuery(LOC_ID, null, DATE, null, null);

        when(tableService.getAvailableTables(query)).thenReturn(List.of(
                new TableResponse("table-1", 1, LOC_ID, "Main street", "https://img", 1, null),
                new TableResponse("table-2", 2, LOC_ID, "Main street", "https://img", 1, null)
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
    }

    @Test
    void shouldReturn400WhenGuestsIsNotANumber() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", "abc"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid number format for guests"));
    }

    @Test
    void method_shouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    void path_shouldReturnTablesPath() {
        assertEquals("/bookings/tables", handler.path());
    }

    @Test
    @DisplayName("Should handle null query parameters by using defaults and returning 200")
    void shouldHandleNullQueryParamsSuccessfully() {
        // Arrange
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(null); // Simulate no query string at all

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        // Assert
        // The handler converts null to Map.of(), parser uses defaults, service returns 200
        assertEquals(200, response.getStatusCode(), "Should return 200 even with no params due to defaults");

        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("tables"), "Response should still contain the tables key");
    }
}
