package com.restaurantbackendapp.model;

public class StaffEmail {
    public String email;
    public String role;
    public String locationId;
    public String createdAt;
    public String addedBy;

    public StaffEmail(String email, String role, String locationId,
                      String createdAt, String addedBy) {
        this.email = email;
        this.role = role;
        this.locationId = locationId;
        this.createdAt = createdAt;
        this.addedBy = addedBy;
    }
}
