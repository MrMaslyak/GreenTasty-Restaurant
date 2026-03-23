package com.restaurantbackendapp.model;

import com.restaurantbackendapp.model.enums.UserRole;

public record User(String userId,
                   String email,
                   UserRole userRole,
                   String firstName,
                   String lastName,
                   String avatarUrl,
                   String createdAt,
                   String updatedAt) {

}