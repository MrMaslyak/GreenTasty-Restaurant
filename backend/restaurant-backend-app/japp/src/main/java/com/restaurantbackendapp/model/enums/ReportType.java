package com.restaurantbackendapp.model.enums;

public enum ReportType {
    RESERVATION,
    ORDER;

    @Override
    public String toString() {
        return this.name();
    }
}
