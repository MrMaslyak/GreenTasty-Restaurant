package com.restaurantbackendapp.model;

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
