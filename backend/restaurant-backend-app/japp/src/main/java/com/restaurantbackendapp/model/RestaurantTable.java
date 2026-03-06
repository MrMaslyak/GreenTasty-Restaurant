package com.restaurantbackendapp.model;

public class RestaurantTable {
    public String tableId;
    public String locationId;
    public Integer capacity;
    public Integer tableNumber;
    public String waiterId;

    public RestaurantTable(String tableId, String locationId,
                           Integer capacity, Integer tableNumber, String waiterId) {
        this.tableId = tableId;
        this.locationId = locationId;
        this.capacity = capacity;
        this.tableNumber = tableNumber;
        this.waiterId = waiterId;
    }
}
