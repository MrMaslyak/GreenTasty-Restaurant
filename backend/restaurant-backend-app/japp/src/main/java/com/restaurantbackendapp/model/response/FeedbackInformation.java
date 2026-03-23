package com.restaurantbackendapp.model.response;

/**
 * Represents information about a feedback for a specific Reservation.
 * It is intended to be a part of {@link com.restaurantbackendapp.model.response.ReservationDetailResponse}
 */
public record FeedbackInformation(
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
) {
}
