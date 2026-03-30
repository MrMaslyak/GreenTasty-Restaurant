package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.util.AvailabilityScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    private ReservationRepository reservationRepository;

    private static final String TABLE_PREFIX = "test";
    private static final String TABLE_NAME = TABLE_PREFIX + "-Reservations";

    @BeforeEach
    void setUp() {
        reservationRepository = new ReservationRepository(TABLE_PREFIX, dynamoDB);
    }

    // ─── FIND BY ID ───────────────────────────────────────────────────────────────

    @Test
    void findByIdShouldReturnReservationWhenFound() {
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(fullReservationItem("res-1"))
                        .build());

        Optional<Reservation> result = reservationRepository.findById("res-1");

        assertTrue(result.isPresent());

        ArgumentCaptor<GetItemRequest> captor = ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDB).getItem(captor.capture());
        assertEquals(TABLE_NAME, captor.getValue().tableName());
        assertEquals("res-1", captor.getValue().key().get("reservationId").s());
    }

    @Test
    void findByIdShouldReturnEmptyWhenNotFound() {
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        Optional<Reservation> result = reservationRepository.findById("non-existent");

        assertTrue(result.isEmpty());
    }

    // ─── SAVE & UPDATE STATUS ─────────────────────────────────────────────────────

    @Test
    void updateStatusShouldSendUpdateItemRequestWithCondition() {
        reservationRepository.updateStatus("res-1", ReservationStatus.RESERVED.toString());

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDB).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals(TABLE_NAME, request.tableName());
        assertEquals("SET #s = :status", request.updateExpression());
        assertEquals("attribute_exists(reservationId)", request.conditionExpression());
        assertEquals(ReservationStatus.RESERVED.toString(), request.expressionAttributeValues().get(":status").s());
    }

    @Test
    void updateStatusShouldThrowExceptionWhenReservationDoesNotExist() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDB).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class,
                () -> reservationRepository.updateStatus("missing-res-id", ReservationStatus.RESERVED.toString()));
    }

    @Test
    void saveShouldSendPutItemRequestWithCondition() {
        Reservation res = new Reservation();
        res.reservationId = "res-new";
        res.status = ReservationStatus.RESERVED;
        res.createdBy = UserRole.CUSTOMER;

        reservationRepository.save(res);

        ArgumentCaptor<PutItemRequest> captor = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(dynamoDB).putItem(captor.capture());
        assertEquals(TABLE_NAME, captor.getValue().tableName());
        assertEquals("attribute_not_exists(reservationId)", captor.getValue().conditionExpression());
    }

    @Test
    void saveShouldThrowExceptionWhenReservationAlreadyExists() {
        Reservation res = new Reservation();
        res.reservationId = "res-duplicate";
        res.status = ReservationStatus.RESERVED;
        res.createdBy = UserRole.CUSTOMER;

        when(dynamoDB.putItem(any(PutItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.class);

        assertThrows(ConditionalCheckFailedException.class, () -> reservationRepository.save(res));
    }

    // ─── CUSTOMER & WAITER QUERIES ────────────────────────────────────────────────

    @Test
    void findByCustomerIdShouldQueryCustomerIndex() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(fullReservationItem("res-1"))).build());

        List<Reservation> result = reservationRepository.findByCustomerId("cust-123");

        assertEquals(1, result.size());

        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(captor.capture());
        assertEquals("customerId-index", captor.getValue().indexName());
        assertEquals("cust-123", captor.getValue().expressionAttributeValues().get(":customerId").s());
    }

    @Test
    void findByWaiterIdShouldIncludeCanceledPlaceholderInExpressionValues() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        reservationRepository.findByWaiterId("waiter@example.com");

        ArgumentCaptor<QueryRequest> requestCaptor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(requestCaptor.capture());

        QueryRequest request = requestCaptor.getValue();
        assertEquals("#s <> :canceled", request.filterExpression());
        assertEquals("waiterId = :waiterId", request.keyConditionExpression());
        assertEquals("waiter@example.com", request.expressionAttributeValues().get(":waiterId").s());
        assertEquals(ReservationStatus.CANCELED.toString(), request.expressionAttributeValues().get(":canceled").s());
    }

    @Test
    void findByWaiterIdAndDateShouldIncludeCanceledPlaceholderInExpressionValues() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        reservationRepository.findByWaiterIdAndDate("waiter@example.com", LocalDate.of(2026, 3, 19));

        ArgumentCaptor<QueryRequest> requestCaptor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(requestCaptor.capture());

        QueryRequest request = requestCaptor.getValue();
        assertEquals("#s <> :canceled", request.filterExpression());
        assertEquals("waiterId = :waiterId AND begins_with(startTime, :date)", request.keyConditionExpression());
        assertEquals("2026-03-19", request.expressionAttributeValues().get(":date").s());
        assertEquals(ReservationStatus.CANCELED.toString(), request.expressionAttributeValues().get(":canceled").s());
    }

    @Test
    void findByWaiterIdAndDateTimeShouldIncludeCanceledPlaceholderAndValidKeyCondition() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        reservationRepository.findByWaiterIdAndDateTime(
                "waiter@example.com",
                LocalDate.of(2026, 3, 19),
                LocalTime.of(12, 30)
        );

        ArgumentCaptor<QueryRequest> requestCaptor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(requestCaptor.capture());

        QueryRequest request = requestCaptor.getValue();
        assertEquals("#s <> :canceled", request.filterExpression());
        assertEquals("waiterId = :waiterId AND startTime = :dateTime", request.keyConditionExpression());
        assertEquals("2026-03-19T12:30", request.expressionAttributeValues().get(":dateTime").s());
        assertEquals(ReservationStatus.CANCELED.toString(), request.expressionAttributeValues().get(":canceled").s());
    }

    @Test
    void findByWaiterIdAndAfterDateTimeShouldIncludeDateTimeInKeyCondition() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        LocalDateTime dateTime = LocalDateTime.of(2026, 3, 19, 14, 0);
        reservationRepository.findByWaiterIdAndAfterDateTime("waiter@example.com", dateTime);

        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(captor.capture());

        QueryRequest request = captor.getValue();
        assertEquals("waiterId = :waiterId AND startTime >= :dateTime", request.keyConditionExpression());
        assertEquals(dateTime.toString(), request.expressionAttributeValues().get(":dateTime").s());
    }

    // ─── UPDATES (5 and 7 args) ───────────────────────────────────────────────────

    @Test
    void update5ArgsShouldFormatUtcTimestampsAndSendRequest() {
        reservationRepository.update("res-1", "2026-03-20", "14:00", "15:30", "4");

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDB).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals("SET startTime = :st, endTime = :et, guestsCount = :gc", request.updateExpression());
        assertEquals("2026-03-20T14:00:00Z", request.expressionAttributeValues().get(":st").s());
        assertEquals("2026-03-20T15:30:00Z", request.expressionAttributeValues().get(":et").s());
        assertEquals("4", request.expressionAttributeValues().get(":gc").n());
    }

    @Test
    void update5ArgsShouldThrowExceptionWhenReservationDoesNotExist() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDB).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class,
                () -> reservationRepository.update("missing-res", "2026-03-20", "14:00", "15:30", "4"));
    }

    @Test
    void update7ArgsShouldFormatUtcTimestampsAndIncludeTableAndLocation() {
        reservationRepository.update("res-1", "2026-03-20", "14:00", "15:30", "4", "table-9", "loc-1");

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDB).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertTrue(request.updateExpression().contains("tableId = :tid"));
        assertTrue(request.updateExpression().contains("locationId = :lid"));
        assertEquals("table-9", request.expressionAttributeValues().get(":tid").s());
        assertEquals("loc-1", request.expressionAttributeValues().get(":lid").s());
    }

    @Test
    void update7ArgsShouldThrowExceptionWhenReservationDoesNotExist() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDB).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class,
                () -> reservationRepository.update("missing-res", "2026-03-20", "14:00", "15:30", "4", "table-9", "loc-1"));
    }

    // ─── FIND TAKEN SLOTS ─────────────────────────────────────────────────────────

    @Test
    void findTakenSlotsShouldParseIsoStringsToMinutes() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(
                        reservationItem("res-1", "2026-03-19T12:30:00Z", "2026-03-19T14:00:00Z")
                ))
                .build());

        List<AvailabilityScheduler.Interval> intervals = reservationRepository.findTakenSlots("table-1", "2026-03-19");

        assertEquals(1, intervals.size());
        assertEquals(750, intervals.get(0).getStart()); // 12 * 60 + 30
        assertEquals(840, intervals.get(0).getEnd());   // 14 * 60 + 0
    }

    @Test
    void findTakenSlotsShouldReturnEmptyListOnException() {
        when(dynamoDB.query(any(QueryRequest.class))).thenThrow(new RuntimeException("DB offline"));

        List<AvailabilityScheduler.Interval> intervals = reservationRepository.findTakenSlots("table-1", "2026-03-19");

        assertTrue(intervals.isEmpty(), "Should return empty list on exception instead of throwing");
    }

    // ─── CONFLICT RESOLUTION & EXISTING METHODS ───────────────────────────────────

    @Test
    void hasConflictCreationShouldReturnTrueWhenTimeIntervalsOverlap() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:30", "13:30");

        assertTrue(conflict);
    }

    @Test
    void hasConflictCreationShouldHonorCleaningBuffer() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "13:14", "14:00");

        assertTrue(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenRequestedStartEqualsCleaningBoundary() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "13:15", "14:00");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldIgnoreMalformedStoredDateTimes() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(
                        reservationItem("res-1", "bad-date", "2026-03-19T13:00:00Z"),
                        reservationItem("res-2", "2026-03-19T12:00:00Z", "bad-date")
                ))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:15", "12:45");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenScanFails() {
        when(dynamoDB.query(any(QueryRequest.class))).thenThrow(RuntimeException.class);

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "2026-03-19", "12:15", "12:45");

        assertFalse(conflict);
    }

    @Test
    void hasConflictCreationShouldReturnFalseWhenRequestedDateTimeIsInvalid() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(reservationItem("res-1", "2026-03-19T12:00:00Z", "2026-03-19T13:00:00Z")))
                .build());

        boolean conflict = reservationRepository.hasConflictCreation("table-1", "not-a-date", "bad-time", "12:45");

        assertFalse(conflict);
    }

    @Test
    void hasConflictUpdateShouldAppendExcludeIdToFilterExpression() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder().items(List.of()).build());

        reservationRepository.hasConflictUpdate("res-self", "table-1", "2026-03-19", "12:00", "13:00");

        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(captor.capture());

        QueryRequest request = captor.getValue();
        assertTrue(request.filterExpression().contains("reservationId <> :selfId"), "Filter should exclude the current reservation");
        assertEquals("res-self", request.expressionAttributeValues().get(":selfId").s());
    }

    private static Map<String, AttributeValue> reservationItem(String reservationId, String startTime, String endTime) {
        return Map.of(
                "reservationId", AttributeValue.builder().s(reservationId).build(),
                "startTime", AttributeValue.builder().s(startTime).build(),
                "endTime", AttributeValue.builder().s(endTime).build(),
                "status", AttributeValue.builder().s(ReservationStatus.RESERVED.toString()).build()
        );
    }

    private static Map<String, AttributeValue> fullReservationItem(String reservationId) {
        return Map.of(
                "reservationId", AttributeValue.builder().s(reservationId).build(),
                "status", AttributeValue.builder().s(ReservationStatus.RESERVED.toString()).build(),
                "startTime", AttributeValue.builder().s("2026-03-19T12:00:00Z").build(),
                "endTime", AttributeValue.builder().s("2026-03-19T13:00:00Z").build(),
                "tableId", AttributeValue.builder().s("table-1").build(),
                "locationId", AttributeValue.builder().s("loc-1").build(),
                "customerId", AttributeValue.builder().s("cust-123").build(),
                "waiterId", AttributeValue.builder().s("waiter@example.com").build(),
                "guestsCount", AttributeValue.builder().n("2").build(),
                "createdBy", AttributeValue.builder().s(UserRole.CUSTOMER.toString()).build()
        );
    }
}
