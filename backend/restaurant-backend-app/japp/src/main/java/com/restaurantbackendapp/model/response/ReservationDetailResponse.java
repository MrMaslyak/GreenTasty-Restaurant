package com.restaurantbackendapp.model.response;

import java.util.*;

public record ReservationDetailResponse(
        String reservationId,
        String status,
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