package com.restaurantbackendapp.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.scheduler.SchedulerClient;
import software.amazon.awssdk.services.scheduler.model.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationSchedulerServiceTest {

    @Mock
    private SchedulerClient schedulerClient;

    private ReservationSchedulerService schedulerService;

    @BeforeEach
    void setUp() {
        schedulerService = new ReservationSchedulerService(schedulerClient);
    }

    @Test
    @DisplayName("Should create schedule with correctly formatted time for HH:mm input")
    void shouldCreateScheduleWithFormattedTime() {
        schedulerService.scheduleAnalyticsTrigger("res-123", "2026-03-30", "15:30");

        ArgumentCaptor<CreateScheduleRequest> captor = ArgumentCaptor.forClass(CreateScheduleRequest.class);
        verify(schedulerClient).createSchedule(captor.capture());

        CreateScheduleRequest request = captor.getValue();
        assertEquals("ReservationFinished-res-123", request.name());
        assertEquals("at(2026-03-30T15:30:00)", request.scheduleExpression());
        assertEquals(ActionAfterCompletion.DELETE, request.actionAfterCompletion());
    }

    @Test
    @DisplayName("Should create lifecycle schedules for status updates and analytics")
    void shouldScheduleReservationLifecycle() {
        schedulerService.scheduleReservationLifecycle("res-123", "2026-03-30", "14:00", "15:30");

        ArgumentCaptor<CreateScheduleRequest> captor = ArgumentCaptor.forClass(CreateScheduleRequest.class);
        verify(schedulerClient, org.mockito.Mockito.times(3)).createSchedule(captor.capture());

        List<CreateScheduleRequest> requests = captor.getAllValues();
        assertEquals("ReservationStarted-res-123", requests.get(0).name());
        assertEquals("ReservationEnded-res-123", requests.get(1).name());
        assertEquals("ReservationFinished-res-123", requests.get(2).name());
        assertEquals("at(2026-03-30T14:00:00)", requests.get(0).scheduleExpression());
        assertEquals("at(2026-03-30T15:30:00)", requests.get(1).scheduleExpression());
    }

    @Test
    @DisplayName("Should trim long ISO timestamp to exactly 19 characters")
    void shouldTrimLongIsoTimestamps() {
        schedulerService.scheduleAnalyticsTrigger("res-123", "2026-03-30", "15:30:00.000Z");

        ArgumentCaptor<CreateScheduleRequest> captor = ArgumentCaptor.forClass(CreateScheduleRequest.class);
        verify(schedulerClient).createSchedule(captor.capture());

        CreateScheduleRequest request = captor.getValue();
        assertEquals("at(2026-03-30T15:30:00)", request.scheduleExpression());
    }

    @Test
    @DisplayName("Should update existing schedule if CreateSchedule throws ConflictException")
    void shouldUpdateScheduleOnConflict() {
        when(schedulerClient.createSchedule(any(CreateScheduleRequest.class)))
                .thenThrow(ConflictException.builder().message("Already exists").build());

        schedulerService.scheduleAnalyticsTrigger("res-123", "2026-03-30", "18:00");

        verify(schedulerClient).createSchedule(any(CreateScheduleRequest.class));
        ArgumentCaptor<UpdateScheduleRequest> captor = ArgumentCaptor.forClass(UpdateScheduleRequest.class);
        verify(schedulerClient).updateSchedule(captor.capture());

        UpdateScheduleRequest updateRequest = captor.getValue();
        assertEquals("ReservationFinished-res-123", updateRequest.name());
        assertEquals("at(2026-03-30T18:00:00)", updateRequest.scheduleExpression());
    }

    @Test
    @DisplayName("Should delete all lifecycle schedules successfully")
    void shouldDeleteScheduleSuccessfully() {
        schedulerService.deleteSchedule("res-123");

        ArgumentCaptor<DeleteScheduleRequest> captor = ArgumentCaptor.forClass(DeleteScheduleRequest.class);
        verify(schedulerClient, org.mockito.Mockito.times(3)).deleteSchedule(captor.capture());

        List<String> names = captor.getAllValues().stream().map(DeleteScheduleRequest::name).toList();
        assertEquals(List.of(
                "ReservationFinished-res-123",
                "ReservationStarted-res-123",
                "ReservationEnded-res-123"
        ), names);
    }

    @Test
    @DisplayName("Should handle ResourceNotFoundException when deleting non-existent schedules")
    void shouldHandleNotFoundOnDelete() {
        when(schedulerClient.deleteSchedule(any(DeleteScheduleRequest.class)))
                .thenThrow(ResourceNotFoundException.builder().message("Not found").build());

        assertDoesNotThrow(() -> schedulerService.deleteSchedule("res-missing"));
        verify(schedulerClient, org.mockito.Mockito.times(3)).deleteSchedule(any(DeleteScheduleRequest.class));
    }
}
