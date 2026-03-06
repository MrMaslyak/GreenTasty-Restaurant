package com.restaurantbackendapp.model.response.feedback_by_location;

public record FeedbackByLocationResponse(
        String id,
        int rate,
        String comment,
        String userName,
        String userAvatarUrl,
        String date,
        String type
) {}
