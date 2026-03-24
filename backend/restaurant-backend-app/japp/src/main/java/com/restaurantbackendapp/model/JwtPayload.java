package com.restaurantbackendapp.model;

import com.restaurantbackendapp.model.enums.UserRole;

public record JwtPayload(String email, UserRole role) {
}
