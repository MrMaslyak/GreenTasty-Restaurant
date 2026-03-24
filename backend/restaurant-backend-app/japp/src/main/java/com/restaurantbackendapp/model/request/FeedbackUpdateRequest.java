package com.restaurantbackendapp.model.request;

public record FeedbackUpdateRequest(
        String feedbackId,
        String comment,
        Integer rating
) {
}
