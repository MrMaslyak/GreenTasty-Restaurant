package com.restaurantbackendapp.model.response;

public record WaiterWithRateResponse(
        String id,
        String fullName,
        Double rating,
        String imageUrl
) {
}
