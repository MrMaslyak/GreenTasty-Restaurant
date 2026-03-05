package com.restaurantbackendapp.model.response;

public record ReservationResponse(
        String reservationId,
        String customerId,
        String waiterId,
        String tableId,
        String date,
        String time,
        Integer guests,
        String status
) {
}
