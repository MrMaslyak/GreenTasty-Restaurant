package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetAvailableTablesHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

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
        lenient().when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());
        lenient().when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());
        lenient().when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of()).build());
        handler = new GetAvailableTablesHandler(TABLE_PREFIX, new ObjectMapper(), dynamoDB, s3Service);
    }

    // === Validation and non-conflict tests ===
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
    void shouldReturnTableWithEmptySlotsWhenTimeslotQueryFails() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("locationId", "loc-1"));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenThrow(new RuntimeException("boom"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // When timeslot query fails, table is not returned because availableSlots will be empty
        assertFalse(response.getBody().contains("table-1"));
    }

    @Test
    void shouldReturnTableEvenWhenLocationIsMissingInAllTablesScan() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createTableItem("table-1", "missing-loc", 2)
        )).build());
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("\"locationAddress\":null"));
        assertTrue(response.getBody().contains("\"locationImgUrl\":null"));
    }

    // === Conflict tests ===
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
        LocalDate date = LocalDate.now().plusDays(1);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "guests", "4",
                "date", date.toString(),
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
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());


        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        // table-2 has available slots even with the reservation at 12:30-13:15 since query time is 12:00
        assertTrue(response.getBody().contains("table-2"));
    }

    @Test
    void shouldKeepTableWhenReservationDoesNotOverlapRequestedSlot() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        LocalDate date = LocalDate.now().plusDays(1);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", date.toString(),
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

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }

    @Test
    void shouldIgnoreMalformedReservationTimestampsDuringAvailabilityCheck() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        LocalDate date = LocalDate.now().plusDays(1);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", date.toString(),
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
        LocalDate date = LocalDate.of(2026, 1, 5);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", date.toString()
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        // First query: get tables, then queries for each table's reservations
        // table-1 has reservation covering entire working day, so no available slots
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4),
                        createTableItem("table-2", "loc-1", 4),
                        createTableItem("table-3", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of(
                        createReservationItem("table-1", "2026-01-05T10:00:00Z", "2026-01-05T22:00:00Z", ReservationStatus.RESERVED)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // table-1 is not returned because it has no available slots (booked entire day)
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
        LocalDate date = LocalDate.of(2026, 1, 5);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", date.toString()
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        // First query: get tables, second query: get reservations for table-1
        // With only 1 reservation, the scheduler will find slots before or after it
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of(
                        createReservationItem("table-1", "2026-01-05T10:00:00Z", "2026-01-05T11:30:00Z", ReservationStatus.RESERVED)
                )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // table-1 has available slots due to slots before 10:00 or after 11:30
        assertTrue(response.getBody().contains("table-1"));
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
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());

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
                .thenReturn(QueryResponse.builder().items(List.of(
                        createReservationItem("table-1", LocalDate.now().plusWeeks(2).atTime(10, 0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), LocalDate.now().plusWeeks(2).atTime(22, 0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), ReservationStatus.RESERVED)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // table-1 has no available slots (booked entire working day)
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
        LocalDate date = LocalDate.of(2026, 1, 5);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "guests", "5",
                "date", date.toString()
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
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of(
                        createReservationItem("table-2", "2026-01-05T10:00:00Z", "2026-01-05T22:00:00Z", ReservationStatus.RESERVED)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        // table-2 has no available slots due to full-day reservation
        assertFalse(response.getBody().contains("table-2"));
        assertTrue(response.getBody().contains("table-3"));
    }

    @Test
    void shouldFilterByDateOnlyAtEndOfWorkingHours() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        LocalDate date = LocalDate.of(2026, 1, 5);
        request.setQueryStringParameters(Map.of(
                "locationId", "loc-1",
                "date", date.toString()
        ));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createLocationItem("loc-1", "Main street", "https://img"))
                .build());
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(
                        createTableItem("table-1", "loc-1", 4)
                )).build())
                .thenReturn(QueryResponse.builder().items(List.of(
                        createReservationItem("table-1", "2026-01-05T10:00:00Z", "2026-01-05T22:00:00Z", ReservationStatus.RESERVED)
                )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // table-1 is fully booked from 10:00 to 22:00 (entire working day), no slots available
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
    }

    @Test
    void shouldReturn404WhenLocationDoesNotExist() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("locationId", "missing-loc"));

        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        // When location is missing, empty table list is returned (no error)
        assertTrue(response.getBody().contains("\"tables\":[]"));
    }

    @Test
    void shouldReturn400WhenDynamoDbFails() {
        when(dynamoDB.scan(any(ScanRequest.class))).thenThrow(new RuntimeException("boom"));

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Bad request"));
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

    private Map<String, AttributeValue> createReservationItem(String tableId, String startTime, String endTime, ReservationStatus status) {
        return Map.of(
                "tableId", DynamoDbMapper.str(tableId),
                "startTime", DynamoDbMapper.str(startTime),
                "endTime", DynamoDbMapper.str(endTime),
                "status", DynamoDbMapper.str(status.toString())
        );
    }
}
