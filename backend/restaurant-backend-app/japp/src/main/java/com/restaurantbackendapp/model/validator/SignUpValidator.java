package com.restaurantbackendapp.model.validator;

import com.restaurantbackendapp.model.request.SignUpRequest;
import com.restaurantbackendapp.util.ValidationUtils;

public  class SignUpValidator {

    public static void validate(SignUpRequest request) {
        ValidationUtils.requireNonBlank(request.firstName, "First name");
        ValidationUtils.requireNonBlank(request.lastName, "Last name");
        ValidationUtils.validateName(request.firstName, "First name");
        ValidationUtils.validateName(request.lastName, "Last name");
        ValidationUtils.requireNonBlank(request.email, "Email");
        ValidationUtils.validateEmail(request.email);
        ValidationUtils.requireNonBlank(request.password, "Password");
        ValidationUtils.validatePassword(request.password);
    }
}
