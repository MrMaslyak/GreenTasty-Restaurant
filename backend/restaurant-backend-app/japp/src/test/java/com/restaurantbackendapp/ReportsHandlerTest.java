package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.repository.ReportRepository;
import com.restaurantbackendapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportsHandlerTest {

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private ObjectMapper objectMapper;
    private ReportsHandler reportsHandler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        reportsHandler = new ReportsHandler(reportRepository, userRepository, objectMapper);
        when(context.getLogger()).thenReturn(logger);
    }

    @Test
    void handleRequestShouldPersistOrderReportDerivedFromAnalyticsPayload() throws Exception {
        Reservation reservation = reservation("waiter@example.com", "loc-1", "2026-03-19T12:00:00Z", "2026-03-19T13:30:00Z");
        ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                reservation,
                List.of(
                        feedback("fb-1", 4, FeedbackType.CUISINE_EXPERIENCE),
                        feedback("fb-2", 5, FeedbackType.SERVICE_QUALITY)
                ),
                87.40,
                2
        );
        when(userRepository.findById("waiter@example.com")).thenReturn(Optional.of(
                new User("waiter@example.com", "waiter@example.com", UserRole.WAITER, "Jane", "Doe", null, null, null)
        ));

        reportsHandler.handleRequest(eventWithPayload(payload), context);

        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(reportCaptor.capture());

        Report savedReport = reportCaptor.getValue();
        assertEquals("loc-1", savedReport.locationId());
        assertEquals("waiter@example.com", savedReport.waiterId());
        assertEquals("Jane Doe", savedReport.waiterName());
        assertEquals(ReportType.Order, savedReport.reportType());
        assertEquals(87.40, savedReport.orderSum());
        assertEquals(4, savedReport.feedbackRating());
        assertEquals(90, savedReport.reservationDuration());
        assertEquals("2026-03-19T13:30", savedReport.timestamp().toString());
    }

    @Test
    void handleRequestShouldPersistReservationReportAndFallbackToWaiterIdWhenUserMissing() throws Exception {
        Reservation reservation = reservation("missing@example.com", "loc-2", "2026-03-19T14:00:00", "2026-03-19T15:00:00");
        ReservationAnalyticsPayload payload = new ReservationAnalyticsPayload(
                reservation,
                List.of(feedback("fb-3", 5, FeedbackType.SERVICE_QUALITY)),
                0.0,
                0
        );
        when(userRepository.findById("missing@example.com")).thenReturn(Optional.empty());

        reportsHandler.handleRequest(eventWithPayload(payload), context);

        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(reportCaptor.capture());

        Report savedReport = reportCaptor.getValue();
        assertEquals(ReportType.RESERVATION, savedReport.reportType());
        assertNull(savedReport.orderSum());
        assertEquals(5, savedReport.feedbackRating());
        assertEquals("missing@example.com", savedReport.waiterName());
        assertEquals(60, savedReport.reservationDuration());
        assertEquals("2026-03-19T15:00", savedReport.timestamp().toString());
    }

    @Test
    void handleRequestShouldSkipMalformedMessagesAndContinueProcessingBatch() throws Exception {
        Reservation reservation = reservation("waiter@example.com", "loc-3", "bad-start", "bad-end");
        ReservationAnalyticsPayload validPayload = new ReservationAnalyticsPayload(
                reservation,
                null,
                null,
                0
        );
        when(userRepository.findById("waiter@example.com")).thenReturn(Optional.of(
                new User("waiter@example.com", "waiter@example.com", UserRole.WAITER, "Sam", "Smith", null, null, null)
        ));

        SQSEvent event = new SQSEvent();
        SQSEvent.SQSMessage invalidMessage = new SQSEvent.SQSMessage();
        invalidMessage.setMessageId("bad-message");
        invalidMessage.setBody("not-json");

        SQSEvent.SQSMessage validMessage = new SQSEvent.SQSMessage();
        validMessage.setMessageId("good-message");
        validMessage.setBody(objectMapper.writeValueAsString(validPayload));

        event.setRecords(List.of(invalidMessage, validMessage));

        reportsHandler.handleRequest(event, context);

        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).save(reportCaptor.capture());
        verify(userRepository).findById("waiter@example.com");
        assertEquals("Sam Smith", reportCaptor.getValue().waiterName());
        assertNull(reportCaptor.getValue().feedbackRating());
        assertNull(reportCaptor.getValue().reservationDuration());
    }

    @Test
    void handleRequestShouldIgnoreEmptyEvents() {
        reportsHandler.handleRequest(new SQSEvent(), context);

        verify(reportRepository, never()).save(org.mockito.ArgumentMatchers.any());
        verify(userRepository, never()).findById(org.mockito.ArgumentMatchers.anyString());
    }

    private SQSEvent eventWithPayload(ReservationAnalyticsPayload payload) throws Exception {
        SQSEvent.SQSMessage message = new SQSEvent.SQSMessage();
        message.setMessageId("message-1");
        message.setBody(objectMapper.writeValueAsString(payload));

        SQSEvent event = new SQSEvent();
        event.setRecords(List.of(message));
        return event;
    }

    private Reservation reservation(String waiterId, String locationId, String startTime, String endTime) {
        return new Reservation(
                "reservation-1",
                "customer-1",
                waiterId,
                "table-1",
                locationId,
                4,
                startTime,
                endTime,
                ReservationStatus.FINISHED,
                false,
                UserRole.CUSTOMER,
                "2026-03-18T10:00:00Z"
        );
    }

    private FeedbackInformation feedback(String feedbackId, Integer rating, FeedbackType type) {
        return new FeedbackInformation(
                feedbackId,
                "comment",
                "2026-03-19T13:30:00Z",
                "Jane",
                false,
                true,
                "Doe",
                "loc-1",
                rating,
                type
        );
    }
}

