package com.restaurantbackendapp.model.response;

public record OrderInformation (
    String orderId,
    String completedAt,
    String createdAt,
    String dishes,
    String status,
    String totalPrice,
    String waiterId
){}
