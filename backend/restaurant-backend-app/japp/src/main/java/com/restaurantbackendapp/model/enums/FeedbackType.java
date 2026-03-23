package com.restaurantbackendapp.model.enums;

public enum FeedbackType {
    CUISINE_EXPERIENCE,
    SERVICE_QUALITY;

    @Override
    public String toString() {
        return this.name();
    }
}
