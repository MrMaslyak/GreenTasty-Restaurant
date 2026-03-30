package com.restaurantbackendapp.service.reservationstrategy;

import com.restaurantbackendapp.model.Reservation;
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
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerFetchStrategyTest {

    @Mock
    private ReservationRepository reservationRepository;

    private CustomerFetchStrategy fetchStrategy;
    private final String customerEmail = "customer@example.com";

    @BeforeEach
    void setUp() {
        fetchStrategy = new CustomerFetchStrategy();
    }

    @Test
    @DisplayName("Should fetch all reservations by customer email and ignore query parameters")
    void fetchShouldReturnAllReservationsAndIgnoreQuery() {
        // Arrange
        // Even if we provide specific date/time filters, they should be ignored
        ReservationsQuery query = new ReservationsQuery(LocalDate.now(), LocalTime.now(), 10);
        List<Reservation> mockReservations = List.of(new Reservation(), new Reservation());

        when(reservationRepository.findByCustomerId(customerEmail)).thenReturn(mockReservations);

        // Act
        List<Reservation> result = fetchStrategy.fetch(reservationRepository, customerEmail, query);

        // Assert
        assertEquals(2, result.size());
        verify(reservationRepository, times(1)).findByCustomerId(customerEmail);
        // Verify that no other specialized search methods were called
        verifyNoMoreInteractions(reservationRepository);
    }

    @Test
    @DisplayName("Should return the detail list unchanged in filterDetails")
    void filterDetailsShouldReturnOriginalList() {
        // Arrange
        ReservationsQuery query = new ReservationsQuery(LocalDate.now(), LocalTime.now(), 5);
        List<ReservationDetailResponse> details = List.of(
                mock(ReservationDetailResponse.class),
                mock(ReservationDetailResponse.class)
        );

        // Act
        List<ReservationDetailResponse> result = fetchStrategy.filterDetails(details, query);

        // Assert
        assertSame(details, result, "The returned list should be the exact same instance");
        assertEquals(2, result.size());
    }
}
