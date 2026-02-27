//package com.restaurantbackendapp.model.validator;
//
//import com.restaurantbackendapp.model.request.SignInRequest;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//
//import static org.junit.jupiter.api.Assertions.*;
//
//class SignInValidatorTest {
//    @Test
//    @DisplayName("Throws on illegal email")
//    void throwsOnIllegalEmail() {
//        var request = new SignInRequest("john.doe@@@mail.com", "password") ;
//        assertThrows(IllegalArgumentException.class, () -> SignInValidator.validate(request));
//    }
//
//    @Test
//    @DisplayName("Throws on blank email")
//    void throwsOnBlankEmail() {
//        var request = new SignInRequest("", "password") ;
//        assertThrows(IllegalArgumentException.class, () -> SignInValidator.validate(request));
//    }
//
//    @Test
//    @DisplayName("Throws on blank password")
//    void throwsOnBlankPassword() {
//        var request = new SignInRequest("john.doe@mail.com", "  ") ;
//        var exception = assertThrows(IllegalArgumentException.class, () -> SignInValidator.validate(request));
//        var expectedMessage = "Password is required";
//        var actualMessage = exception.getMessage();
//        assertEquals(expectedMessage, actualMessage);
//    }
//
//    @Test
//    @DisplayName("Throws on null password")
//    void throwsOnNullPassword() {
//        var request = new SignInRequest("john.doe@mail.com",null) ;
//        var exception = assertThrows(IllegalArgumentException.class, () -> SignInValidator.validate(request));
//        var expectedMessage = "Password is required";
//        var actualMessage = exception.getMessage();
//        assertEquals(expectedMessage, actualMessage);
//    }
//}