package com.restaurantbackendapp.model.validator;

import com.restaurantbackendapp.model.request.SignInRequest;
import com.restaurantbackendapp.util.ValidationUtils;

public class SignInValidator {
    public static void validate(SignInRequest request) {
        ValidationUtils.validateEmail(request.getEmail());
        ValidationUtils.requireNonBlank(request.getEmail(), "email");
        ValidationUtils.requireNonBlank(request.getPassword(), "password");
    }
}
