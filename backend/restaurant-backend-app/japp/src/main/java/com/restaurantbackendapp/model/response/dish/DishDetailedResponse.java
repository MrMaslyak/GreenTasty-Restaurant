package com.restaurantbackendapp.model.response.dish;

public record DishDetailedResponse(
        String id,
        String name,
        Double price,
        Integer weight,
        String imageUrl,
        Integer calories,
        String carbohydrates,
        String description,
        String fats,
        String protein,
        String vitamins
) {
}