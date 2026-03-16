package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.enums.ReservationStatus;

public record CreateReservationResponse(
        String reservationId,
        String customerId,
        String waiterId,
        String tableId,
        String date,
        String time,
        Integer guests,
        ReservationStatus status
) {
}
