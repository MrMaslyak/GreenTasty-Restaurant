package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.repository.DishRepository;

import javax.inject.Inject;
import java.util.List;

public class MenuService {
    private final DishRepository dishRepository;

    @Inject
    public MenuService(DishRepository dishRepository) {
        this.dishRepository = dishRepository;
    }


    public DishResponse getDishById(String id) {
            return null;
    }

    public List<DishResponse> getMenu(String dishType, String sort) {
        return null;
    }
}
