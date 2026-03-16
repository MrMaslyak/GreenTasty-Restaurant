package com.restaurantbackendapp.model.response;

public record DishResponse(
        String id,
        String name,
        Double price,
        Integer weight,
        String imageUrl
) {

}
