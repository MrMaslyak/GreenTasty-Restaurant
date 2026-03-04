package com.restaurantbackendapp.model.response;

public record LocationResponse(
        String id,
        String address,
        String description,
        Integer totalCapacity,
        Double averageOccupancy,
        String imageUrl,
        Double rating
) {}

