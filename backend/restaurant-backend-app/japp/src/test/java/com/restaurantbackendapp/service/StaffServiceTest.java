package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.response.WaiterResponse;
import com.restaurantbackendapp.model.response.WaiterWithRateResponse;
import com.restaurantbackendapp.repository.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock
    private StaffRepository staffRepository;

    private StaffService staffService;

    @BeforeEach
    void setUp() {
        staffService = new StaffService(staffRepository);
    }

    @Test
    @DisplayName("Should correctly calculate rating and concatenate full name")
    void shouldReturnWaiterWithCalculatedRating() {
        WaiterResponse mockWaiter = new WaiterResponse(
                "w-1", "John", "Doe", 3, 15, "http://image.jpg"
        );
        when(staffRepository.getWaiterById("w-1")).thenReturn(Optional.of(mockWaiter));

        WaiterWithRateResponse result = staffService.getWaiterById("w-1");

        assertEquals("w-1", result.id());
        assertEquals("John Doe", result.fullName());
        assertEquals(5.0, result.rating());
        assertEquals("http://image.jpg", result.imageUrl());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException for invalid IDs")
    void shouldThrowExceptionForInvalidId() {
        assertThrows(IllegalArgumentException.class, () -> staffService.getWaiterById(null));
        assertThrows(IllegalArgumentException.class, () -> staffService.getWaiterById(""));
    }

    @Test
    @DisplayName("Should handle null fields by providing default empty strings")
    void shouldHandleNullNamesAndImage() {
        WaiterResponse mockWaiter = new WaiterResponse(
                "w-2", null, null, 0, 0, null
        );
        when(staffRepository.getWaiterById("w-2")).thenReturn(Optional.of(mockWaiter));

        WaiterWithRateResponse result = staffService.getWaiterById("w-2");

        assertEquals(" ", result.fullName());
        assertEquals("", result.imageUrl());
        assertEquals(-1.0, result.rating());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when repository returns empty Optional")
    void shouldThrowExceptionWhenResponseIsEmpty() {
        when(staffRepository.getWaiterById("not-found")).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> staffService.getWaiterById("not-found"));

        assertEquals("response is null or empty", exception.getMessage());
    }

    @Test
    @DisplayName("Should provide empty string when imageUrl is null or empty")
    void shouldHandleNullOrEmptyImageUrl() {
        WaiterResponse nullImageWaiter = new WaiterResponse("w-null", "John", "Doe", 0, 0, null);
        when(staffRepository.getWaiterById("w-null")).thenReturn(Optional.of(nullImageWaiter));

        WaiterResponse emptyImageWaiter = new WaiterResponse("w-empty", "John", "Doe", 0, 0, "");
        when(staffRepository.getWaiterById("w-empty")).thenReturn(Optional.of(emptyImageWaiter));

        assertEquals("", staffService.getWaiterById("w-null").imageUrl());
        assertEquals("", staffService.getWaiterById("w-empty").imageUrl());
    }

    @Test
    @DisplayName("Should default ratingCount and ratingSum to zero when they are null")
    void shouldHandleNullRatingFields() {
        WaiterResponse nullRatingsWaiter = new WaiterResponse("w-4", "Jane", "Smith", null, null, "img.png");
        when(staffRepository.getWaiterById("w-4")).thenReturn(Optional.of(nullRatingsWaiter));

        WaiterWithRateResponse result = staffService.getWaiterById("w-4");

        assertEquals(-1.0, result.rating());
        verify(staffRepository).getWaiterById("w-4");
    }

    @Test
    @DisplayName("Should return -1.0 rating when ratingCount is zero to avoid division by zero")
    void shouldReturnMinusOneWhenNoRatings() {
        WaiterResponse mockWaiter = new WaiterResponse(
                "w-3", "Jane", "Smith", 0, 0, "img.png"
        );
        when(staffRepository.getWaiterById("w-3")).thenReturn(Optional.of(mockWaiter));

        WaiterWithRateResponse result = staffService.getWaiterById("w-3");

        assertEquals(-1.0, result.rating());
    }
}
