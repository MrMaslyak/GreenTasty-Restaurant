package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.service.AnalyticsPayloadBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationStatusCheckerTest {

    @Mock
    private AnalyticsPayloadBuilder payloadBuilder;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private SqsClient sqsClient;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private ReservationStatusChecker checker;

    @BeforeEach
    void setUp() {
        checker = new ReservationStatusChecker(payloadBuilder, reservationRepository, sqsClient, new ObjectMapper(), "reservation-finished-queue");
        when(context.getLogger()).thenReturn(logger);
    }

    @Test
    void handleRequestShouldReturnWhenReservationIdMissing() {
        Void result = checker.handleRequest(Map.of(), context);

        assertNull(result);
        verifyNoInteractions(payloadBuilder, reservationRepository);
        verify(logger).log("ERROR: No reservationId found in event payload.");
    }

    @Test
    void handleRequestShouldUpdateStatusWhenTargetStatusProvided() {
        checker.handleRequest(Map.of("reservationId", "res-1", "targetStatus", "IN_PROGRESS"), context);

        verify(reservationRepository).updateStatus("res-1", "IN_PROGRESS");
        verifyNoInteractions(payloadBuilder, sqsClient);
        verify(logger).log(contains("SUCCESS: Updated reservation res-1 status to IN_PROGRESS"));
    }

    @Test
    void handleRequestShouldSkipWhenPayloadMissing() {
        when(payloadBuilder.buildPayload("res-1")).thenReturn(Optional.empty());

        checker.handleRequest(Map.of("reservationId", "res-1"), context);

        verify(payloadBuilder).buildPayload("res-1");
        verifyNoInteractions(sqsClient, reservationRepository);
        verify(logger).log("SKIP: Reservation res-1 does not exist in DB.");
    }

    @Test
    void handleRequestShouldSkipCanceledReservation() {
        ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                reservation("res-2", ReservationStatus.CANCELED),
                null,
                null,
                0
        );
        when(payloadBuilder.buildPayload("res-2")).thenReturn(Optional.of(payload));

        checker.handleRequest(Map.of("reservationId", "res-2"), context);

        verifyNoInteractions(sqsClient, reservationRepository);
        verify(logger).log("SKIP: Reservation res-2 is CANCELED.");
    }

    @Test
    void handleRequestShouldSendAnalyticsPayloadToSqsWhenReservationValid() {
        ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                reservation("res-3", ReservationStatus.FINISHED),
                null,
                23.0,
                3
        );
        when(payloadBuilder.buildPayload("res-3")).thenReturn(Optional.of(payload));
        when(sqsClient.getQueueUrl(any(GetQueueUrlRequest.class))).thenReturn(
                GetQueueUrlResponse.builder().queueUrl("https://sqs.local/queue").build()
        );

        checker.handleRequest(Map.of("reservationId", "res-3"), context);

        verify(sqsClient).getQueueUrl(any(GetQueueUrlRequest.class));
        verify(sqsClient).sendMessage(any(SendMessageRequest.class));
        verify(logger).log(contains("SUCCESS: Analytics data sent to SQS for reservation: res-3"));
    }

    @Test
    void handleRequestShouldCatchAndLogFailures() {
        when(payloadBuilder.buildPayload("res-4")).thenThrow(new RuntimeException("db unavailable"));

        checker.handleRequest(Map.of("reservationId", "res-4"), context);

        verify(logger).log("ERROR: Failed to process reservation res-4. Reason: db unavailable");
    }

    private Reservation reservation(String reservationId, ReservationStatus status) {
        return new Reservation(
                reservationId,
                "customer-1",
                "waiter-1",
                "table-1",
                "loc-1",
                2,
                "2026-03-30T10:00:00Z",
                "2026-03-30T11:00:00Z",
                status,
                false,
                UserRole.CUSTOMER,
                "2026-03-29T10:00:00Z"
        );
    }
}
