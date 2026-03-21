package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocationService Tests")
public class LocationServiceTest {

    @Mock
    private LocationRepository locationRepository;

    private LocationService locationService;

    @BeforeEach
    void setUp() {
        locationService = new LocationService(locationRepository);
    }

    @Test
    @DisplayName("Should return list of locations from repository")
    void shouldReturnAllLocationsFromRepository() {
        // Given
        List<LocationResponse> mockLocations = Arrays.asList(
                new LocationResponse("loc-1", "Address 1", "Desc 1", 50, 75.0, "url1", 4.5),
                new LocationResponse("loc-2", "Address 2", "Desc 2", 100, 50.0, "url2", 4.8)
        );
        when(locationRepository.getAllLocations()).thenReturn(mockLocations);

        // When
        List<LocationResponse> result = locationService.getAllLocations();

        // Then
        assertEquals(2, result.size());
        assertEquals("loc-1", result.get(0).id());
        assertEquals("loc-2", result.get(1).id());
        verify(locationRepository, times(1)).getAllLocations();
    }

    @Test
    @DisplayName("Should return empty list when repository returns no locations")
    void shouldReturnEmptyListWhenRepositoryIsEmpty() {
        // Given
        when(locationRepository.getAllLocations()).thenReturn(Collections.emptyList());

        // When
        List<LocationResponse> result = locationService.getAllLocations();

        // Then
        assertTrue(result.isEmpty());
        verify(locationRepository, times(1)).getAllLocations();
    }

    @Test
    @DisplayName("Should propagate exceptions thrown by repository")
    void shouldPropagateExceptionFromRepository() {
        // Given
        when(locationRepository.getAllLocations()).thenThrow(new RuntimeException("DB Error"));

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> locationService.getAllLocations());
        assertEquals("DB Error", exception.getMessage());
        verify(locationRepository, times(1)).getAllLocations();
    }

    @Test
    @DisplayName("Should return list of location options from repository")
    void shouldReturnLocationOptionsFromRepository() {
        // Given
        List<LocationBriefResponse> mockOptions = Arrays.asList(
                new LocationBriefResponse("loc-1", "Address 1"),
                new LocationBriefResponse("loc-2", "Address 2")
        );
        when(locationRepository.getLocationOptions()).thenReturn(mockOptions);

        // When
        List<LocationBriefResponse> result = locationService.getLocationOptions();

        // Then
        assertEquals(2, result.size());
        assertEquals("loc-1", result.get(0).id());
        assertEquals("loc-2", result.get(1).id());
        verify(locationRepository, times(1)).getLocationOptions();
    }
}