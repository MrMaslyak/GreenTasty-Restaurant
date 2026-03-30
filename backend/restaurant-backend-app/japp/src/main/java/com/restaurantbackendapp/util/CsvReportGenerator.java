package com.restaurantbackendapp.util;

import com.restaurantbackendapp.service.ReportService;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CsvReportGenerator {

    private final String startDate;
    private final String endDate;

    private final List<String> locationRows = new ArrayList<>();
    private final List<String> staffRows = new ArrayList<>();

    public CsvReportGenerator(String startDate, String endDate) {
        this.startDate = startDate;
        this.endDate = endDate;

        locationRows.add("Location,Report period start,Report period end,Orders processed within location,Delta of orders processed (%),Average cuisine Feedback (1 to 5),Minimum cuisine Feedback (1 to 5),Delta of average cuisine Feedback (%),Revenue for orders (USD),Delta of revenue (%)");

        staffRows.add("Location,Waiter,Waiter's e-mail,Report period start,Report period end,Waiter working hours,Waiter Orders processed,Orders with Feedback,Percentage of Orders with Feedback (%),Delta of Waiter Orders processed (%),Average Service Feedback (1 to 5),Minimum Service Feedback (1 to 5),Delta of Average Service Feedback (%)");
    }

    public void addLocationRow(String locationName, ReportService.LocationMetrics curr, ReportService.LocationMetrics prev) {
        String row = String.join(",",
                escape(locationName), startDate, endDate,
                String.valueOf(curr.ordersProcessed),
                escape(ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed)),
                String.format(Locale.US, "%.1f", curr.avgCuisineFeedback),
                String.valueOf(curr.minCuisineFeedback),
                escape(ReportUtils.getFormattedDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback)),
                String.format(Locale.US, "%.2f", curr.revenue),
                escape(ReportUtils.getFormattedDelta(curr.revenue, prev.revenue))
        );
        locationRows.add(row);
    }

    public void addStaffRow(String locationName, ReportService.StaffMetrics curr, ReportService.StaffMetrics prev) {
        String row = String.join(",",
                escape(locationName), escape(curr.waiterName), escape(curr.waiterId), startDate, endDate,
                String.valueOf(curr.workedHours), String.valueOf(curr.ordersProcessed),
                String.valueOf(curr.ordersWithFeedback),
                String.format(Locale.US, "%.0f%%", curr.feedbackPercentage),
                escape(ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed)),
                String.format(Locale.US, "%.1f", curr.avgServiceFeedback),
                String.valueOf(curr.minServiceFeedback),
                escape(ReportUtils.getFormattedDelta(curr.avgServiceFeedback, prev.avgServiceFeedback))
        );
        staffRows.add(row);
    }

    public byte[] generateCsvBytes() {
        StringBuilder sb = new StringBuilder();

        sb.append('\ufeff');

        sb.append("--- LOCATION COMPARISON ---\n");
        for (String row : locationRows) {
            sb.append(row).append("\n");
        }

        sb.append("\n--- STAFF PERFORMANCE ---\n");
        for (String row : staffRows) {
            sb.append(row).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}