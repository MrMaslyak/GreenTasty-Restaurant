package com.restaurantbackendapp.model.validator;

import com.restaurantbackendapp.model.request.SignInRequest;
import com.restaurantbackendapp.util.ValidationUtils;

public class SignInValidator {
    public static void validate(SignInRequest request) {
        ValidationUtils.requireNonBlank(request.getEmail(), "Email");
        ValidationUtils.requireNonBlank(request.getPassword(), "Password");
        ValidationUtils.validateEmail(request.getEmail());
    }
}
