package com.restaurantbackendapp.model;

public record LocationReportRow(
        String locationName,
        String reportPeriodStart,
        String reportPeriodEnd,
        int ordersProcessed,
        String ordersProcessedDelta,
        String avgCuisineFeedback,
        int minCuisineFeedback,
        String avgCuisineFeedbackDelta,
        double revenue,
        String revenueDelta
) {}