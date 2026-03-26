package com.restaurantbackendapp.util;

public class ReportUtils {

    private ReportUtils() {}

    public static String getFormattedDelta(double current, double previous) {
        return formatDelta(calculateDelta(current, previous));
    }

    /**
     * Calculates the percentage growth or decline (delta) between the current and previous periods.
     * <p>
     * If the previous value is 0, it returns 100% growth if the current value is greater than 0,
     * to avoid division by zero errors.
     *
     * @param current  The metric value from the current period.
     * @param previous The metric value from the previous period.
     * @return The calculated delta percentage.
     */
    public static double calculateDelta(double current, double previous) {
        if (previous == 0) return current > 0 ? 100.0 : 0.0;
        return ((current - previous) / previous) * 100.0;
    }

    /**
     * Formats the raw delta double value into a user-friendly string representation.
     * <p>
     * It rounds the value to the nearest integer and appends a '+' sign for positive values
     * along with a '%' symbol (e.g., "+15%", "-5%", "0%").
     *
     * @param delta The calculated raw delta percentage.
     * @return A formatted string ready for display.
     */
    public static String formatDelta(double delta) {
        long rounded = Math.round(delta);
        if (rounded > 0) return "+" + rounded + "%";
        if (rounded < 0) return rounded + "%";
        return "0%";
    }
}
