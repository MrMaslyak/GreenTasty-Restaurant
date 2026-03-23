package com.restaurantbackendapp.model.enums;

public enum DishType {
    APPETIZER,
    MAIN_COURSE,
    DESSERT;

    @Override
    public String toString() {
        return this.name();
    }
}
