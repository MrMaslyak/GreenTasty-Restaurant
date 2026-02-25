package com.restaurantbackendapp.model;

//Это вложенный объект внутри Order — одна позиция в заказе
public class DishItem {
    public String dishId;
    public String name;
    public String description;
    public Integer quantity;
    public Double pricePerUnit;

    public DishItem(String dishId, String name, String description,
                    Integer quantity, Double pricePerUnit) {
        this.dishId = dishId;
        this.name = name;
        this.description = description;
        this.quantity = quantity;
        this.pricePerUnit = pricePerUnit;
    }
}
