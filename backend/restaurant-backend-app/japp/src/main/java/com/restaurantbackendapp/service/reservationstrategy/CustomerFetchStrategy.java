package com.restaurantbackendapp.service.reservationstrategy;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.repository.ReservationRepository;

import java.util.List;

public class CustomerFetchStrategy implements ReservationFetchStrategy {
    /**
     * Fetches all reservations made by a specific customer. No filtering is performed, the query is ignored.
     *
     * @param reservationRepository the repository to query from
     * @param userEmail             the email address of the customer
     * @param query                 the {@link ReservationsQuery} containing filter criteria (ignored for customers)
     * @return a list of all {@link Reservation} objects made by the customer
     */
    @Override
    public List<Reservation> fetch(ReservationRepository reservationRepository, String userEmail, ReservationsQuery query) {
        return reservationRepository.findByCustomerId(userEmail);
    }

    /**
     * Returns the detail responses unchanged without applying any filters.
     *
     * @param details the list of {@link ReservationDetailResponse} objects to filter
     * @param query   the {@link ReservationsQuery} containing filter criteria (ignored for customers)
     * @return the same list of details unchanged
     */
    @Override
    public List<ReservationDetailResponse> filterDetails(List<ReservationDetailResponse> details, ReservationsQuery query) {
        return details;
    }

}
