package com.restaurantbackendapp.model.response.feedback_by_location;

public class SortObject {
    private String direction;
    private String property;
    private boolean ascending;
    private String nullHandling;
    private boolean ignoreCase;

    public SortObject(String direction, String property, boolean ascending) {
        this.direction = direction;
        this.property = property;
        this.ascending = ascending;
        this.nullHandling = "NATIVE";
        this.ignoreCase = false;
    }

    public String getDirection() { return direction; }
    public String getProperty() { return property; }
    public boolean isAscending() { return ascending; }
    public String getNullHandling() { return nullHandling; }
    public boolean isIgnoreCase() { return ignoreCase; }
}