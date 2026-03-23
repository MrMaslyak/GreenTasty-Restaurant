package com.restaurantbackendapp.model;

import com.restaurantbackendapp.model.enums.FeedbackType;

/**
 * General-purpose Feedback model that represents a Feedback object in the database
 */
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