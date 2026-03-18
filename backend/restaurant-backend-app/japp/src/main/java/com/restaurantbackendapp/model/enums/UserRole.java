package com.restaurantbackendapp.model.enums;

public enum UserRole {
    CUSTOMER,
    WAITER,
    ADMIN;

    @Override
    public String toString() {
        return this.name();
    }
}
