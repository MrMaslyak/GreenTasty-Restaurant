package com.restaurantbackendapp.service.reservationstrategy;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.repository.ReservationRepository;

import java.util.List;

/**
 * Strategy interface for fetching reservations based on different user roles.
 */
public interface ReservationFetchStrategy {
    /**
     * Fetches reservations from the repository based on the provided user ID and query parameters.
     *
     * @param repository the {@link ReservationRepository} to query from
     * @param userId     the identifier of the user (customer email or waiter ID)
     * @param query      the {@link ReservationsQuery} containing optional filter criteria
     * @return a list of {@link Reservation} objects matching the criteria, or an empty list if none found
     */
    List<Reservation> fetch(ReservationRepository repository, String userId, ReservationsQuery query);

    /**
     * Applies role-specific filtering to a list of reservation detail responses after the initial fetch operation.
     *
     * @param details the list of {@link ReservationDetailResponse} objects to filter
     * @param query   the {@link ReservationsQuery} containing filter criteria
     * @return a filtered list of {@link ReservationDetailResponse} objects
     */
    List<ReservationDetailResponse> filterDetails(List<ReservationDetailResponse> details, ReservationsQuery query);
}
