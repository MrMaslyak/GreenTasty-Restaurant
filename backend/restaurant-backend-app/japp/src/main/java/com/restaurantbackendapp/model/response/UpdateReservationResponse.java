package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.enums.ReservationStatus;

public record UpdateReservationResponse(
        String reservationId,
        String locationAddress,
        String customerId,
        String waiterId,
        String tableId,
        Integer tableNumber,
        String locationId,
        String date,
        String time,
        Integer guests,
        ReservationStatus status
) {
}
