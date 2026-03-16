package com.restaurantbackendapp.model.response;

public record WaiterInformationResponse(
        String waiterId,
        String firstName,
        String lastName,
        String role,
        String avatarUrl,
        Double waiterRate
) { }
