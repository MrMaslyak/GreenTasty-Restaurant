package com.restaurantbackendapp.model.response;

import java.util.*;

public record ReservationDetailResponse(
        String reservationId,
        String status,
        String locationAddress,
        String date,
        String timeSlot,
        Integer guestsNumber,
        Integer preOrder,
        List<FeedbackInformation> feedbacks
) {
    public String getReservationId() {
        return reservationId;
    }

    public List<Object> getFeedbacks() {
        return Arrays.asList(feedbacks.toArray());
    }
}