package com.restaurantbackendapp.model;

import java.util.List;

public class MenuItem {
    public String dishId;
    public String name;
    public String category;
    public Double price;
    public List<String> ingredients;
    public Boolean isAvailable;
    public String createdAt;
    public Integer orderCount;

    public MenuItem(String dishId,
                    String name,
                    String category,
                    Double price,
                    List<String> ingredients,
                    Boolean isAvailable,
                    String createdAt,
                    Integer orderCount) {
        this.dishId = dishId;
        this.name = name;
        this.category = category;
        this.price = price;
        this.ingredients = ingredients;
        this.isAvailable = isAvailable;
        this.createdAt = createdAt;
        this.orderCount = orderCount;
    }
}
