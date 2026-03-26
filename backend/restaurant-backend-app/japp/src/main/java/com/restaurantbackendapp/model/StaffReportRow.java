package com.restaurantbackendapp.model;

public record StaffReportRow(
        String locationName,
        String waiterName,
        String waiterEmail,
        String reportPeriodStart,
        String reportPeriodEnd,
        int workingHours,
        int ordersProcessed,
        int ordersWithFeedback,
        String feedbackPercentage,
        String ordersProcessedDelta,
        String avgServiceFeedback,
        int minServiceFeedback,
        String avgServiceFeedbackDelta
) {}
