package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.model.enums.FeedbackType;

public record CreateFeedbackResponse (
        String feedbackId,
        String reservationId,
        String locationId,
        FeedbackType type,
        Integer rating,
        String comment,
        Boolean isAnonymous,
        Boolean isModerated,
        String createdAt
) { }
