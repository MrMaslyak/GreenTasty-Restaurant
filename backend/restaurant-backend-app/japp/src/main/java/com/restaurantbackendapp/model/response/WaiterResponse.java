package com.restaurantbackendapp.model.response;

public record WaiterResponse(
        String id,
        String firstName,
        String lastName,
        Integer ratingCount,
        Integer ratingSum,
        String imageUrl
) {

}
