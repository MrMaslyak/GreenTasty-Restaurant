package com.restaurantbackendapp.model;

public class RestaurantTable {
    public String tableId;
    public String locationId;
    public Integer capacity;
    public Boolean isActive;

    public RestaurantTable(String tableId, String locationId,
                           Integer capacity, Boolean isActive) {
        this.tableId = tableId;
        this.locationId = locationId;
        this.capacity = capacity;
        this.isActive = isActive;
    }
}
