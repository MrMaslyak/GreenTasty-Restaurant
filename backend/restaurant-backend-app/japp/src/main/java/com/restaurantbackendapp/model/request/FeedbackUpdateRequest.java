package com.restaurantbackendapp.model.request;

public record FeedbackUpdateRequest(
        String comment,
        Integer rating
) {
}
