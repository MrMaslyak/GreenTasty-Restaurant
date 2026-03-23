package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.enums.ClientType;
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
        Integer tableCapacity,
        Integer preOrder,
        String waiterId,
        ClientType clientType,
        String clientName,
        List<FeedbackInformation> feedbacks
) {
    public String getReservationId() {
        return reservationId;
    }

    public String waiterId() {
        return waiterId;
    }
}