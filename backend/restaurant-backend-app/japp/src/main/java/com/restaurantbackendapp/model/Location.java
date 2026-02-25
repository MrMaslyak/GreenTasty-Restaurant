package com.restaurantbackendapp.model;

public class Location {
    public String locationId;
    public String name;
    public String address;
    public Double rating;
    public String imageUrl;
    public String createdAt;

    public Location(String locationId, String name, String address,
                    Double rating, String imageUrl, String createdAt) {
        this.locationId = locationId;
        this.name = name;
        this.address = address;
        this.rating = rating;
        this.imageUrl = imageUrl;
        this.createdAt = createdAt;
    }
}
