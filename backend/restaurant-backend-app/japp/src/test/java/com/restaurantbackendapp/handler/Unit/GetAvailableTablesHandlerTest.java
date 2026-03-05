package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.GetAvailableTablesHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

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

    private GetAvailableTablesHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        handler = new GetAvailableTablesHandler(TABLE_PREFIX, new ObjectMapper(), dynamoDB);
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

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
        assertTrue(response.getBody().contains("table-2"));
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
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of(
                createTableItem("table-1", "loc-1", 4),
                createTableItem("table-2", "loc-1", 6)
        )).build());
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
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of(
                createTableItem("table-1", "loc-1", 4)
        )).build());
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
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of(
                createTableItem("table-1", "loc-1", 4)
        )).build());
        when(dynamoDB.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                createReservationItem("table-1", "invalid", "2026-01-01T13:00:00Z", "Active")
        )).build());

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("table-1"));
    }

    @Test
    void shouldReturn400WhenOnlyDateIsProvided() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(Map.of("date", "2026-01-01"));

        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Both date and time are required"));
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

