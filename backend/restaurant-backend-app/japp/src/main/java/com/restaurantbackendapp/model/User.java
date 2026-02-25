package com.restaurantbackendapp.model;

public class User {
    public String userId;
    public String email;
    public String firstName;
    public String lastName;
    public String role;
    public String photoUrl;
    public String createdAt;
    public String updatedAt;

    public User(String userId, String email, String firstName,
                String lastName, String role, String photoUrl,
                String createdAt, String updatedAt) {
        this.userId = userId;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.photoUrl = photoUrl;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
