package com.restaurantbackendapp.model.response;

public class LocationBriefResponse {
    private final String id;
    private final String address;

    public LocationBriefResponse(String id, String address) {
        this.id = id;
        this.address = address;
    }

    public String getId() {
        return id;
    }

    public String getAddress() {
        return address;
    }
}