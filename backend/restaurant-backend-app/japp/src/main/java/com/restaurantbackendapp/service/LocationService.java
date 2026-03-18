package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import javax.inject.Inject;
import java.util.List;

public class LocationService {
    private final LocationRepository locationRepository;

    @Inject
    public LocationService(LocationRepository locationRepository) {
        this.locationRepository = locationRepository;
    }

    public List<LocationResponse> getAllLocations() {
        return locationRepository.getAllLocations();
    }

    public List<LocationBriefResponse> getLocationOptions() {
        return locationRepository.getLocationOptions();
    }
}