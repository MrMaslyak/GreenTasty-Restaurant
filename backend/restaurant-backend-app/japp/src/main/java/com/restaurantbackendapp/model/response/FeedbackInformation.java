package com.restaurantbackendapp.model.response;

public record FeedbackInformation (
        String feedbackId,
        String comment,
        String createdAt,
        String firstName,
        Boolean isAnonymous,
        Boolean isModerated,
        String lastName,
        String locationId,
        Integer rating,
        String type
) {}
