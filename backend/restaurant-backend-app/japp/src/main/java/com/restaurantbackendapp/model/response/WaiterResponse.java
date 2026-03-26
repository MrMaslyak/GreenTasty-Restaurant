package com.restaurantbackendapp.model.response;

import com.restaurantbackendapp.util.DynamoDbAttributeHelper;

public record WaiterResponse(
        String id,
        String firstName,
        String lastName,
        Integer ratingCount,
        Integer ratingSum,
        String imageUrl
) {

}
