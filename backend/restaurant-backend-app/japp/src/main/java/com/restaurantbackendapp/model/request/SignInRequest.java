package com.restaurantbackendapp.model.request;

public class SignInRequest {
    public String email;
    public String password;

    public SignInRequest() {}
    public SignInRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public String getEmail() { return email; }
    public String getPassword() { return password; }
}