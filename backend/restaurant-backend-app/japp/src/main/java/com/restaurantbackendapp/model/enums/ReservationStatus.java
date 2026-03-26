package com.restaurantbackendapp.model.enums;

public enum ReservationStatus {
    RESERVED,           // The reservation is yet to start
    IN_PROGRESS,        // The reservation is currently in progress
    SERVICE_PROVIDED,   // The has ended
    FINISHED,           // The reservation has ended and received a feedback
    CANCELED;           // The reservation is canceled

    @Override
    public String toString() {
        return this.name();
    }
}
