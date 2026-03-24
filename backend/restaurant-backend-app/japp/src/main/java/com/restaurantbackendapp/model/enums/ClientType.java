package com.restaurantbackendapp.model.enums;

public enum ClientType {
    CUSTOMER,
    WAITER;

    @Override
    public String toString() {
        return this.name();
    }
}
