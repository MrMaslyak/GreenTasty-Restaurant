package com.restaurantbackendapp.model.response;

public class SignInResponse {
    public String idToken;
    public String accessToken;
    public String refreshToken;
    public String username;
    public String role;

    public SignInResponse() {}
    public SignInResponse(String idToken, String accessToken, String refreshToken, String username, String role) {
        this.idToken = idToken;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.username = username;
        this.role = role;
    }
}