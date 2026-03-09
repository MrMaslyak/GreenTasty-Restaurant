package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetAvailableTablesHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.RestaurantConstants.TIME_TO_EAT_MIN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class GetAvailableTablesHandlerTest {

    private static final String TABLE_PREFIX = "dev";

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    @Mock
    private S3Service s3Service;

    private GetAvailableTablesHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        handler = new GetAvailableTablesHandler(TABLE_PREFIX, new ObjectMapper(), dynamoDB, s3Service);
    }

    @Test
    void shouldReturnAllTablesWhenNoFiltersProvided() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createTableItem("table-1", "loc-1", 2),
                createTableItem("table-2", "loc-1", 6)
        )).build());
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        // Mock timeslot generation - no reservations for either table
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("availableSlots"));
    }

    @Test
    void shouldApplyGuestsFilterWithoutLocationId() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", "4"));

        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createTableItem("table-1", "loc-1", 2),
                createTableItem("table-2", "loc-1", 4),
                createTableItem("table-3", "loc-1", 6)
        )).build());
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        // Mock timeslot generation
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("table-3"));
    }

    @Test
    void shouldApplyCombinedLocationGuestsDateAndTimeFilters() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "guests", "4",
                "date", "2026-01-01",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        // First query: get tables by location, second+ queries: timeslot generation
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4),
                        createTableItem("table-2", "loc-1", 6)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-2", "2026-01-01T12:30:00Z", "2026-01-01T13:15:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertFalse(response.getBody().contains("table-2"));
    }

    @Test
    void shouldKeepTableWhenReservationDoesNotOverlapRequestedSlot() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-01",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "2026-01-01T14:00:00Z", "2026-01-01T15:00:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }

    @Test
    void shouldIgnoreMalformedReservationTimestampsDuringAvailabilityCheck() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-01",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "invalid", "2026-01-01T13:00:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }

    /**
     * Date is set, time is not set
     */
    @Test
    void shouldFilterByEntireWorkingDayWhenOnlyDateIsProvided() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-05"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4),
                        createTableItem("table-2", "loc-1", 4),
                        createTableItem("table-3", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "2026-01-05T14:00:00Z", "2026-01-05T15:30:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("table-3"));
    }

    /**
     * Date is set, time is not set
     */
    @Test
    void shouldFilterByEntireWorkingDayAndNotShowTablesBookedAnytimeThatDay() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-05"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "2026-01-05T10:00:00Z", "2026-01-05T11:30:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("table-1"));
    }

    @Test
    void shouldShowAllTablesWhenDateOnlyAndNoReservationsExist() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-05"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4),
                        createTableItem("table-2", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
    }

    /**
     * Time is set, date is not set
     */
    @Test
    void shouldFilterByTimeRangeAcrossTodayAndOneMonthWhenOnlyTimeIsProvided() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4),
                        createTableItem("table-2", "loc-1", 4),
                        createTableItem("table-3", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        // Reservation within the one-month range (2 weeks from today)
        LocalDateTime reservationStart = LocalDate.now().plusWeeks(2).atTime(12, 0);
        LocalDateTime reservationEnd = reservationStart.plusMinutes(TIME_TO_EAT_MIN);
        String startStr = reservationStart.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String endStr = reservationEnd.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", startStr, endStr, "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("table-3"));
    }

    /**
     * Ignore reservations
     */
    @Test
    void shouldFilterByTimeButExcludeReservationsOutsideOneMonthRange() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        // Reservation is beyond one month, table-1 should be available
        LocalDateTime reservationStart = LocalDate.now().plusMonths(2).atTime(10, 0);
        LocalDateTime reservationEnd = reservationStart.plusMinutes(TIME_TO_EAT_MIN);
        String startStr = reservationStart.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String endStr = reservationEnd.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", startStr, endStr, "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }


    /**
     * Time is set, date is not set
     */
    @Test
    void shouldNotMarkTableAsBookedWhenTimeDoesNotOverlapInTimeOnlyQuery() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "time", "12:00"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        // Reservation within one-month range but at a different time (no overlap with 12:00)
        LocalDateTime reservationStart = LocalDate.now().plusWeeks(1).atTime(14, 0);
        LocalDateTime reservationEnd = reservationStart.plusMinutes(TIME_TO_EAT_MIN);
        String startStr = reservationStart.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String endStr = reservationEnd.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", startStr, endStr, "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }

    @Test
    void shouldReturn400WhenGuestsIsNotANumber() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("guests", "abc"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid number format for guests"));
    }

    /**
     * Date is set, time is not set, guests is set
     */
    @Test
    void shouldApplyCombinedGuestAndDateOnlyFilters() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "guests", "5",
                "date", "2026-01-05"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 5),
                        createTableItem("table-2", "loc-1", 6),
                        createTableItem("table-3", "loc-1", 6)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-2", "2026-01-05T14:00:00Z", "2026-01-05T15:30:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertFalse(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("table-3"));
    }

    @Test
    void shouldFilterByDateOnlyAtEndOfWorkingHours() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", "2026-01-05"
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "2026-01-05T21:00:00Z", "2026-01-05T22:00:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertFalse(response.getBody().contains("table-1"));
    }

    @Test
    void shouldReturn400WhenTimeCreatesCrossDaySlot() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of(
                "date", "2026-01-01",
                "time", "23:30"
        ));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Time must be within a single day"));
    }

    @Test
    void shouldReturn404WhenLocationDoesNotExist() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("locationId", "missing-loc"));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location with ID missing-loc not found."));
    }

    @Test
    void shouldReturn500WhenDynamoDbFails() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(new RuntimeException("boom"));

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
    }

    private Map<String, AttributeValue> createTableItem(String tableId, String locationId, int capacity) {
        return Map.of(
                "tableId", DynamoDbMapper.str(tableId),
                "locationId", DynamoDbMapper.str(locationId),
                "capacity", DynamoDbMapper.num(Integer.toString(capacity))
        );
    }

    private Map<String, AttributeValue> createLocationItem(String locationId, String address, String imageUrl) {
        return Map.of(
                "locationId", DynamoDbMapper.str(locationId),
                "address", DynamoDbMapper.str(address),
                "imageUrl", DynamoDbMapper.str(imageUrl)
        );
    }

    private Map<String, AttributeValue> createReservationItem(String tableId, String startTime, String endTime, String status) {
        return Map.of(
                "tableId", DynamoDbMapper.str(tableId),
                "startTime", DynamoDbMapper.str(startTime),
                "endTime", DynamoDbMapper.str(endTime),
                "status", DynamoDbMapper.str(status)
        );
    }
}
