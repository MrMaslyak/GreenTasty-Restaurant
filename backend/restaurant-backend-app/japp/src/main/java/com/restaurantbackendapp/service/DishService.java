package com.restaurantbackendapp.service;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.repository.DishRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import javax.inject.Inject;

import java.util.List;

public class DishService {
    private final DishRepository dishRepository;
    private final LocationRepository locationRepository;

    @Inject
    public DishService(DishRepository dishRepository, LocationRepository locationRepository) {
        this.dishRepository = dishRepository;
        this.locationRepository = locationRepository;
    }

    public List<DishResponse> getPopularDishes() {
        int popularityThreshold = 10;
        int limit = 4;
        return dishRepository.getPopularDishes(popularityThreshold, limit);
    }

    public List<DishResponse> getSpecialityDishes(String locationId, LambdaLogger logger) throws ItemNotFoundException {
        if (!locationRepository.locationExists(locationId, logger)) {
            throw new ItemNotFoundException("Location not found");
        }
        return dishRepository.getSpecialityDishes(locationId);
    }
}