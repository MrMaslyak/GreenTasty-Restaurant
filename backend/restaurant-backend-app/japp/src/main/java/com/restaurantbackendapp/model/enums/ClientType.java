package com.restaurantbackendapp.model.enums;

public enum ClientType {
    CUSTOMER,
    ANONYMOUS;

    @Override
    public String toString() {
        return this.name();
    }
}
