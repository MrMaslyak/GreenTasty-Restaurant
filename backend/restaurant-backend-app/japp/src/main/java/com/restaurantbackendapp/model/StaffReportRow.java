package com.restaurantbackendapp.model;

public record StaffReportRow(
        String locationName,
        String waiterName,
        String waiterEmail,
        String reportPeriodStart,
        String reportPeriodEnd,
        int workingHours,
        int ordersProcessed,
        String ordersProcessedDelta,
        String avgServiceFeedback,
        int minServiceFeedback,
        String avgServiceFeedbackDelta
) {}
