package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.ReservationStatus;

public record UpdateReservationResponse(
        String reservationId,
        String locationAddress,
        String customerId,
        String waiterId,
        String tableId,
        Integer tableNumber,
        String date,
        String time,
        Integer guests,
        ReservationStatus status
) {
}
