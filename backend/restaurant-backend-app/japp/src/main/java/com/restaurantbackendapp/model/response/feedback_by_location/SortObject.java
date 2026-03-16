package com.restaurantbackendapp.model.response.feedback_by_location;

public record SortObject(
        String direction,
        String property,
        boolean ascending,
        String nullHandling,
        boolean ignoreCase
) {
    public SortObject(String direction, String property, boolean ascending) {
        this(direction, property, ascending, "NATIVE", false);
    }
}