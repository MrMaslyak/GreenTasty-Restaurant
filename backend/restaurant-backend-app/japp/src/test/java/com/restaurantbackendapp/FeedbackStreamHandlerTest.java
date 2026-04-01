package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.DynamodbEvent;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.StreamRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.service.AnalyticsPayloadBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeedbackStreamHandlerTest {

    @Mock
    private AnalyticsPayloadBuilder payloadBuilder;

    @Mock
    private SqsClient sqsClient;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private FeedbackStreamHandler handler;

    @BeforeEach
    void setUp() {
        handler = new FeedbackStreamHandler(payloadBuilder, sqsClient, new ObjectMapper(), "queue-url");
        lenient().when(context.getLogger()).thenReturn(logger);
    }

    @Test
    void handleRequestShouldSendMessageForInsertRecordWhenPayloadExists() {
        DynamodbEvent.DynamodbStreamRecord record = streamRecord("INSERT", "reservation-1");
        DynamodbEvent event = eventOf(record);
        ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                new Reservation(
                        "reservation-1",
                        "customer-1",
                        "waiter-1",
                        "table-1",
                        "loc-1",
                        2,
                        "2026-03-30T10:00:00Z",
                        "2026-03-30T11:00:00Z",
                        ReservationStatus.FINISHED,
                        false,
                        UserRole.CUSTOMER,
                        "2026-03-29T10:00:00Z"
                ),
                null,
                18.5,
                2
        );
        when(payloadBuilder.buildPayload("reservation-1")).thenReturn(Optional.of(payload));

        Void result = handler.handleRequest(event, context);

        assertNull(result);
        verify(payloadBuilder).buildPayload("reservation-1");
        verify(sqsClient).sendMessage(any(SendMessageRequest.class));
        verify(logger).log(contains("Successfully routed full Feedback Payload"));
    }

    @Test
    void handleRequestShouldSkipWhenReservationIdIsMissing() {
        DynamodbEvent.DynamodbStreamRecord record = streamRecord("INSERT", null);

        handler.handleRequest(eventOf(record), context);

        verify(payloadBuilder, never()).buildPayload(any());
        verify(sqsClient, never()).sendMessage(any(SendMessageRequest.class));
        verify(logger).log("Skipping record: reservationId is null");
    }

    @Test
    void handleRequestShouldLogWarningWhenPayloadDoesNotExist() {
        DynamodbEvent.DynamodbStreamRecord record = streamRecord("MODIFY", "reservation-2");
        when(payloadBuilder.buildPayload("reservation-2")).thenReturn(Optional.empty());

        handler.handleRequest(eventOf(record), context);

        verify(sqsClient, never()).sendMessage(any(SendMessageRequest.class));
        verify(logger).log("Warning: Received feedback for non-existent reservation: reservation-2");
    }

    @Test
    void handleRequestShouldIgnoreNonInsertAndNonModifyEvents() {
        DynamodbEvent.DynamodbStreamRecord record = streamRecord("REMOVE", "reservation-3");

        handler.handleRequest(eventOf(record), context);

        verifyNoInteractions(payloadBuilder);
        verifyNoInteractions(sqsClient);
        verify(logger, never()).log(contains("Successfully routed full Feedback Payload"));
    }

    @Test
    void handleRequestShouldCatchAndLogProcessingErrors() {
        DynamodbEvent.DynamodbStreamRecord record = streamRecord("INSERT", "reservation-4");
        when(payloadBuilder.buildPayload("reservation-4")).thenThrow(new RuntimeException("boom"));

        handler.handleRequest(eventOf(record), context);

        verify(logger).log("Error processing stream record: boom");
    }

    private DynamodbEvent eventOf(DynamodbEvent.DynamodbStreamRecord record) {
        DynamodbEvent event = mock(DynamodbEvent.class);
        when(event.getRecords()).thenReturn(List.of(record));
        return event;
    }

    private DynamodbEvent.DynamodbStreamRecord streamRecord(String eventName, String reservationId) {
        DynamodbEvent.DynamodbStreamRecord record = mock(DynamodbEvent.DynamodbStreamRecord.class);
        StreamRecord streamRecord = mock(StreamRecord.class);

        AttributeValue reservationIdValue = mock(AttributeValue.class);
        lenient().when(reservationIdValue.getS()).thenReturn(reservationId);

        when(record.getEventName()).thenReturn(eventName);
        lenient().when(record.getDynamodb()).thenReturn(streamRecord);
        lenient().when(streamRecord.getNewImage()).thenReturn(Map.of("reservationId", reservationIdValue));

        if (reservationId == null) {
            when(streamRecord.getNewImage()).thenReturn(Map.of());
        }

        return record;
    }
}
