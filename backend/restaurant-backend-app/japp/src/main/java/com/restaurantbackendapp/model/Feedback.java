package com.restaurantbackendapp.model;

import com.restaurantbackendapp.model.enums.FeedbackType;

public record Feedback(
        String feedbackId,
        String reservationId,
        String locationId,
        String avatarUrl,
        FeedbackType type,
        Integer rating,
        String comment,
        String firstName,
        String lastName,
        Boolean isAnonymous,
        Boolean isModerated,
        String createdAt,
        String updatedAt) {
}