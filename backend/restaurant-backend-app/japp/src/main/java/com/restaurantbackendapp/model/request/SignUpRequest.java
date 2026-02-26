package com.restaurantbackendapp.model.request;


public class SignUpRequest {
    public String firstName;
    public String lastName;
    public String email;
    public String password;

    // Нужен пустой конструктор для Jackson ObjectMapper
    public SignUpRequest() {}

    public SignUpRequest(String firstName, String lastName,
                         String email, String password) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.password = password;
    }



}
