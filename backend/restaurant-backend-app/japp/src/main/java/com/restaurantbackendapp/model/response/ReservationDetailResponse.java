package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.enums.ReservationStatus;

import java.util.List;

public record ReservationDetailResponse(
        String reservationId,
        ReservationStatus status,
        String locationAddress,
        String locationId,
        Integer tableNumber,
        String date,
        String timeSlot,
        Integer guestsNumber,
        Integer preOrder,
        String waiter,
        List<FeedbackInformation> feedbacks
) {
    public String getReservationId() {
        return reservationId;
    }

    public String waiterId() {
        return waiter;
    }
}