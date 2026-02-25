package com.restaurantbackendapp.model;

import java.util.List;

public class Order {
    public String orderId;
    public String reservationId;
    public String waiterId;
    public List<DishItem> dishes;
    public Double totalPrice;
    public String status;
    public String createdAt;
    public String completedAt;

    public Order(String orderId, String reservationId, String waiterId,
                 List<DishItem> dishes, Double totalPrice, String status,
                 String createdAt, String completedAt) {
        this.orderId = orderId;
        this.reservationId = reservationId;
        this.waiterId = waiterId;
        this.dishes = dishes;
        this.totalPrice = totalPrice;
        this.status = status;
        this.createdAt = createdAt;
        this.completedAt = completedAt;
    }
}
