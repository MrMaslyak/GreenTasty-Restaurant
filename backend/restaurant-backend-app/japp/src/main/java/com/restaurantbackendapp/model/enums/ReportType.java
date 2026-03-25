package com.restaurantbackendapp.model.enums;

public enum ReportType {
    RESERVATION,
    Order;

    @Override
    public String toString() {
        return this.name();
    }
}
