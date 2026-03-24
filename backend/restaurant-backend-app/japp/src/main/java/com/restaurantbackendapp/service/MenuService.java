package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.enums.DishType;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import com.restaurantbackendapp.repository.DishRepository;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MenuService {
    private final DishRepository dishRepository;

    @Inject
    public MenuService(DishRepository dishRepository) {
        this.dishRepository = dishRepository;
    }


    public DishDetailedResponse getDishById(String id) throws ItemNotFoundException {
        return dishRepository.findById(id)
                .orElseThrow(() -> new ItemNotFoundException("Dish with ID " + id + " not found"));
    }

    public List<MenuItemsResponse> getMenu(String dishType, String sort) {
        if (dishType != null && !dishType.trim().isEmpty()) {
            try {
                DishType.valueOf(dishType.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid dishType: '" + dishType + "'. Allowed values: APPETIZER, MAIN_COURSE, DESSERT");
            }
        }
        List<MenuItemsResponse> dishes = dishRepository.findAllSummary(dishType);

        if (sort != null && !sort.trim().isEmpty()) {
            dishes = applySorting(dishes, sort);
        }

        return dishes;
    }

    public String getStaticMenu() {

        return null;
    }

    /**
     * Helper method to sort dishes based on a sort rule (e.g., "price,desc" or "popularity,asc").
     */
    private List<MenuItemsResponse> applySorting(List<MenuItemsResponse> dishes, String sortRule) {
        String[] parts = sortRule.split(",");
        String field = parts[0].trim();
        boolean isDesc = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc");

        Comparator<MenuItemsResponse> comparator = null;

        if ("price".equalsIgnoreCase(field)) {
            comparator = Comparator.comparing(MenuItemsResponse::price, Comparator.nullsLast(Double::compareTo));
        } else if ("popularity".equalsIgnoreCase(field)) {
            comparator = Comparator.comparing(MenuItemsResponse::orderCount, Comparator.nullsLast(Integer::compareTo));
        } else if ("calories".equalsIgnoreCase(field)) {
            comparator = Comparator.comparing(MenuItemsResponse::calories, Comparator.nullsLast(Integer::compareTo));
        }

        if (comparator == null) {
            return dishes;
        }

        if (isDesc) {
            comparator = comparator.reversed();
        }

        List<MenuItemsResponse> sortedDishes = new ArrayList<>(dishes);
        sortedDishes.sort(comparator);

        return sortedDishes;
    }
}
