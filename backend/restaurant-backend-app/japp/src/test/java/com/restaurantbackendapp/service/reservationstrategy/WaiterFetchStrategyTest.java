package com.restaurantbackendapp.service.reservationstrategy;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WaiterFetchStrategyTest {

    @Mock
    private ReservationRepository reservationRepository;

    private WaiterFetchStrategy fetchStrategy;
    private final String waiterId = "waiter-123";

    @BeforeEach
    void setUp() {
        fetchStrategy = new WaiterFetchStrategy();
    }

    // --- FETCH LOGIC TESTS ---

    @Test
    @DisplayName("Should fetch by Date and Time when both are provided")
    void fetchShouldUseDateAndTime() {
        LocalDate date = LocalDate.now().plusDays(1);
        LocalTime time = LocalTime.of(18, 0);
        ReservationsQuery query = new ReservationsQuery(date, time, null);

        Reservation res = new Reservation();
        res.status = ReservationStatus.RESERVED;

        when(reservationRepository.findByWaiterIdAndDateTime(waiterId, date, time))
                .thenReturn(List.of(res));

        List<Reservation> result = fetchStrategy.fetch(reservationRepository, waiterId, query);

        assertEquals(1, result.size());
        verify(reservationRepository).findByWaiterIdAndDateTime(waiterId, date, time);
    }

    @Test
    @DisplayName("Should return empty list if provided DateTime is in the 'cleaned' past")
    void fetchShouldReturnEmptyForPastDateTime() {
        // Logic: LocalDateTime.now() minus (Eating Time + Cleaning Time)
        // Let's assume a date far in the past
        LocalDate pastDate = LocalDate.now().minusYears(1);
        LocalTime pastTime = LocalTime.of(10, 0);
        ReservationsQuery query = new ReservationsQuery(pastDate, pastTime, null);

        List<Reservation> result = fetchStrategy.fetch(reservationRepository, waiterId, query);

        assertTrue(result.isEmpty());
        verifyNoInteractions(reservationRepository);
    }

    @Test
    @DisplayName("Should fetch by Date only when time is null")
    void fetchShouldUseDateOnly() {
        LocalDate futureDate = LocalDate.now().plusDays(2);
        ReservationsQuery query = new ReservationsQuery(futureDate, null, null);

        when(reservationRepository.findByWaiterIdAndDate(waiterId, futureDate))
                .thenReturn(List.of(new Reservation()));

        fetchStrategy.fetch(reservationRepository, waiterId, query);

        verify(reservationRepository).findByWaiterIdAndDate(waiterId, futureDate);
    }

    @Test
    @DisplayName("Should fetch by Time only (assuming today) when date is null")
    void fetchShouldUseTimeOnlyWithTodayDate() {
        LocalTime futureTime = LocalTime.now().plusHours(2);
        ReservationsQuery query = new ReservationsQuery(null, futureTime, null);

        when(reservationRepository.findByWaiterIdAndDateTime(eq(waiterId), eq(LocalDate.now()), eq(futureTime)))
                .thenReturn(List.of(new Reservation()));

        fetchStrategy.fetch(reservationRepository, waiterId, query);

        verify(reservationRepository).findByWaiterIdAndDateTime(waiterId, LocalDate.now(), futureTime);
    }

    @Test
    @DisplayName("Should fetch all active if no filters provided")
    void fetchShouldReturnAllActiveIfQueryEmpty() {
        ReservationsQuery query = new ReservationsQuery(null, null, null);

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq(waiterId), any(LocalDateTime.class)))
                .thenReturn(List.of());

        fetchStrategy.fetch(reservationRepository, waiterId, query);

        verify(reservationRepository).findByWaiterIdAndAfterDateTime(eq(waiterId), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("Should filter out statuses other than RESERVED or IN_PROGRESS")
    void fetchShouldFilterStatuses() {
        ReservationsQuery query = new ReservationsQuery(null, null, null);

        Reservation reserved = new Reservation(); reserved.status = ReservationStatus.RESERVED;
        Reservation inProgress = new Reservation(); inProgress.status = ReservationStatus.IN_PROGRESS;
        Reservation finished = new Reservation(); finished.status = ReservationStatus.FINISHED;
        Reservation canceled = new Reservation(); canceled.status = ReservationStatus.CANCELED;

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq(waiterId), any(LocalDateTime.class)))
                .thenReturn(List.of(reserved, inProgress, finished, canceled));

        List<Reservation> result = fetchStrategy.fetch(reservationRepository, waiterId, query);

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(r ->
                r.status == ReservationStatus.RESERVED || r.status == ReservationStatus.IN_PROGRESS));
    }

    // --- FILTER DETAILS TESTS ---

    @Test
    @DisplayName("Should filter details by table number if present in query")
    void filterDetailsShouldFilterByTableNumber() {
        ReservationsQuery query = new ReservationsQuery(null, null, 5);

        ReservationDetailResponse r1 = mock(ReservationDetailResponse.class);
        when(r1.tableNumber()).thenReturn(5);

        ReservationDetailResponse r2 = mock(ReservationDetailResponse.class);
        when(r2.tableNumber()).thenReturn(10);

        List<ReservationDetailResponse> details = List.of(r1, r2);

        List<ReservationDetailResponse> result = fetchStrategy.filterDetails(details, query);

        assertEquals(1, result.size());
        assertEquals(5, result.get(0).tableNumber());
    }

    @Test
    @DisplayName("Should return original list if table number is null in query")
    void filterDetailsShouldReturnOriginalIfNoTableFilter() {
        ReservationsQuery query = new ReservationsQuery(null, null, null);
        List<ReservationDetailResponse> details = List.of(mock(ReservationDetailResponse.class));

        List<ReservationDetailResponse> result = fetchStrategy.filterDetails(details, query);

        assertEquals(details, result);
    }

    @Test
    @DisplayName("Should return empty list if provided Time is before firstActiveReservation (Line 52)")
    void fetchShouldReturnEmptyForPastTimeOnly() {
        // Logic: threshold is roughly (90 + 15) = 105 mins ago
        // We provide a time 3 hours ago to trigger the if (time.isBefore)
        LocalTime pastTime = LocalTime.now().minusHours(3);
        ReservationsQuery query = new ReservationsQuery(null, pastTime, null);

        List<Reservation> result = fetchStrategy.fetch(reservationRepository, waiterId, query);

        assertTrue(result.isEmpty(), "Should return empty list for past time filter");
        verifyNoInteractions(reservationRepository);
    }

    @Test
    @DisplayName("Should fetch using today's date when only Time is provided (Line 57)")
    void fetchShouldUseTodayDateForTimeOnlyQuery() {
        // Provide a time in the future to pass the Line 52 check
        LocalTime futureTime = LocalTime.now().plusHours(2);
        ReservationsQuery query = new ReservationsQuery(null, futureTime, null);

        LocalDate today = LocalDate.now();
        Reservation activeRes = new Reservation();
        activeRes.status = ReservationStatus.RESERVED;

        // Line 57: verifies it calls findByWaiterIdAndDateTime with today's date
        when(reservationRepository.findByWaiterIdAndDateTime(waiterId, today, futureTime))
                .thenReturn(List.of(activeRes));

        List<Reservation> result = fetchStrategy.fetch(reservationRepository, waiterId, query);

        assertEquals(1, result.size());
        verify(reservationRepository).findByWaiterIdAndDateTime(waiterId, today, futureTime);
    }
}
