package com.restaurantbackendapp.model.response;

public record CustomerSearchResponse(
        String email,
        String firstName,
        String lastName
) {}
