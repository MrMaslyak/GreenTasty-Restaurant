package com.restaurantbackendapp.model.enums;

public enum ReservationStatus {
    RESERVED,
    IN_PROGRESS,
    FINISHED,
    CANCELED;

    @Override
    public String toString() {
        return this.name();
    }
}
