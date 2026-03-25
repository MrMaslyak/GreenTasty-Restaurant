package com.restaurantbackendapp.model.dto;

import com.restaurantbackendapp.model.Order;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.response.FeedbackInformation;

import java.util.List;

public record ReservationAnalyticsPayload(
        Reservation reservation,
        List<FeedbackInformation> feedbacks,
        Double totalOrdersAmount,  // The sum of all orders
        int ordersCount
) {}
