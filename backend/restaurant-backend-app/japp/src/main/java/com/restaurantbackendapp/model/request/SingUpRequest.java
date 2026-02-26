package com.restaurantbackendapp.model.request;

public class SingUpRequest {
    public String firstName;
    public String lastName;
    public String email;
    public String password;

    public SingUpRequest(String firstName, String lastName, String email, String password) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.password = password;
    }
}
