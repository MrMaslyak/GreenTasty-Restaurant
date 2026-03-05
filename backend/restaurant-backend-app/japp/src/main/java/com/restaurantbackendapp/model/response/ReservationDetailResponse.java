package com.restaurantbackendapp.model.response;

import java.util.*;

public record ReservationDetailResponse(
        String reservationId,
        String status,
        String locationAddress,
        String date,
        String timeSlot,
        Integer guestsNumber,
        List<OrderInformation> preOrder,
        List<FeedbackInformation> feedbacks
) {}