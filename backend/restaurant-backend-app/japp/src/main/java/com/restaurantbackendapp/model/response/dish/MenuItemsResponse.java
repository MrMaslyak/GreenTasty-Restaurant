package com.restaurantbackendapp.model.response.dish;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record MenuItemsResponse(
        String id,
        String name,
        Double price,
        Integer weight,
        String imageUrl,
        Boolean isOnStop,
        @JsonIgnore
        Integer calories,
        @JsonIgnore
        Integer orderCount
) {}