package com.restaurantbackendapp.service.reservationstrategy;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.repository.ReservationRepository;

import java.time.LocalDate;
import java.util.List;

public class WaiterFetchStrategy implements ReservationFetchStrategy {

    /**
     * Fetches reservations assigned to a specific waiter with optional date/time filtering.
     * <ul>
     *   <li>If both date and time are specified: returns reservations for that exact date and time</li>
     *   <li>If only date is specified: returns all reservations for that date</li>
     *   <li>If only time is specified: returns reservations for today at that time</li>
     *   <li>If neither date nor time is specified: returns all reservations for the waiter</li>
     * </ul>
     *
     * @param reservationRepository the repository to query from
     * @param waiterId              the unique identifier of the waiter
     * @param query                 the {@link ReservationsQuery} with optional date/time filter criteria
     * @return a list of {@link Reservation} objects assigned to the waiter matching the criteria
     */
    @Override
    public List<Reservation> fetch(ReservationRepository reservationRepository, String waiterId, ReservationsQuery query) {
        if (query.date() != null && query.time() != null) {
            return reservationRepository.findByWaiterIdAndDateTime(waiterId, query.date(), query.time());
        } else if (query.date() != null) {
            return reservationRepository.findByWaiterIdAndDate(waiterId, query.date());
        } else if (query.time() != null) {
            // Assume today's date
            var date = LocalDate.now();
            return reservationRepository.findByWaiterIdAndDateTime(waiterId, date, query.time());
        }
        return reservationRepository.findByWaiterId(waiterId);
    }

    /**
     * Filters reservation detail responses by table number if specified in the query.
     *
     * @param details the list of {@link ReservationDetailResponse} objects to filter
     * @param query   the {@link ReservationsQuery} containing optional table number filter
     * @return a list of reservations filtered by table number, or the original list if no table number is specified
     */
    @Override
    public List<ReservationDetailResponse> filterDetails(List<ReservationDetailResponse> details, ReservationsQuery query) {
        if (query.tableNumber() != null) {
            return details.stream()
                    .filter(r -> query.tableNumber().equals(r.tableNumber()))
                    .toList();
        }
        return details;
    }
}
