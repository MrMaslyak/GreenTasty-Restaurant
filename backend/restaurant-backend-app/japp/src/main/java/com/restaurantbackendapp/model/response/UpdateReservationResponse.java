package com.restaurantbackendapp.model.response;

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
        String status
) {
}
