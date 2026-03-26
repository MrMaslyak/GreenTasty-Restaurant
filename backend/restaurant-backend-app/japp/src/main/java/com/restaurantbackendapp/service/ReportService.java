package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.LocationReportRow;
import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.StaffReportRow;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReportRepository;
import com.restaurantbackendapp.util.ExcelReportGenerator;

import javax.inject.Inject;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class ReportService {

    private final S3Service s3Service;
    private final ReportRepository reportRepository;
    private final LocationRepository locationRepository;

    @Inject
    public ReportService(S3Service s3Service, ReportRepository reportRepository, LocationRepository locationRepository) {
        this.s3Service = s3Service;
        this.reportRepository = reportRepository;
        this.locationRepository = locationRepository;
    }

    public void generateWeeklyReport() {
        System.out.println("Triggered automatic weekly report generation...");
        generateWeeklyReportForDate(LocalDateTime.now());
    }

    /**
     * Generates a weekly Excel report for all locations up to a specific end date.
     * <p>
     * How it works:
     * 1. Calculates the 7-day current period and the preceding 7-day period (for delta calculations).
     * 2. Iterates through all available restaurant locations.
     * 3. Fetches raw events from DynamoDB for both periods.
     * 4. Calculates metrics for the location and its staff.
     * 5. Populates the Excel sheets via ExcelReportGenerator.
     * 6. Uploads the generated .xlsx file to AWS S3.
     *
     * @param endDate The exact date and time up to which the weekly report should be generated.
     */
    public void generateWeeklyReportForDate(LocalDateTime endDate) {
        LocalDateTime startDate = endDate.minusDays(7);
        LocalDateTime previousPeriodStart = endDate.minusDays(14);

        System.out.println("Starting weekly report generation for period: " + startDate + " to " + endDate);

        DateTimeFormatter excelDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        String currentPeriodStartStr = startDate.format(excelDateFormatter);
        String currentPeriodEndStr = endDate.format(excelDateFormatter);

        ExcelReportGenerator excelGenerator = new ExcelReportGenerator(currentPeriodStartStr, currentPeriodEndStr);

        List<LocationBriefResponse> locations = locationRepository.getLocationOptions();

        for (LocationBriefResponse loc : locations) {
            String locationId = loc.id();
            String locationName = loc.address();

            List<Report> currEvents = reportRepository.getReportsByLocationAndDateRange(locationId, startDate, endDate);
            List<Report> prevEvents = reportRepository.getReportsByLocationAndDateRange(locationId, previousPeriodStart, startDate.minusSeconds(1));

            // Calculate Metrics
            LocationMetrics currLocMetrics = calculateLocationMetrics(currEvents);
            LocationMetrics prevLocMetrics = calculateLocationMetrics(prevEvents);

            // Populate Location Sheet
            if (currLocMetrics.ordersProcessed > 0 || prevLocMetrics.ordersProcessed > 0) {
                excelGenerator.addLocationRow(locationName, currLocMetrics, prevLocMetrics);
            }

            Map<String, StaffMetrics> currStaffMetrics = calculateStaffMetrics(currEvents);
            Map<String, StaffMetrics> prevStaffMetrics = calculateStaffMetrics(prevEvents);

            // Populate Staff Sheet
            for (Map.Entry<String, StaffMetrics> entry : currStaffMetrics.entrySet()) {
                String waiterId = entry.getKey();
                StaffMetrics currMetrics = entry.getValue();
                StaffMetrics prevMetrics = prevStaffMetrics.getOrDefault(waiterId, new StaffMetrics(waiterId, currMetrics.waiterName));

                excelGenerator.addStaffRow(locationName, currMetrics, prevMetrics);
            }
        }

        try {
            // Get finished Excel file as bytes and upload
            byte[] excelBytes = excelGenerator.generateExcelBytes();

            String fileName = "weekly_report_" + endDate.format(DateTimeFormatter.ofPattern("yyyy_MM_dd")) + ".xlsx";

            s3Service.uploadToS3(fileName, excelBytes);
            System.out.println("Weekly report successfully generated: " + fileName);

        } catch (IOException e) {
            System.err.println("Error generating Excel file: " + e.getMessage());
            throw new RuntimeException("Failed to generate Excel report", e);
        }
    }

    /**
     * Generates a flat list of formatted table rows for the frontend UI based on user-selected filters.
     * <p>
     * How it works:
     * 1. Calculates the exact duration between startDate and endDate to establish an equal previous period.
     * 2. Fetches raw events from DynamoDB for the selected location and date ranges.
     * 3. Aggregates metrics based on the requested reportType.
     * 4. Formats numbers and calculates delta percentages.
     * 5. Returns a list of fully formatted DTOs ready to be rendered in UI tables.
     *
     * @param locationId ID of the specific restaurant location.
     * @param startDate  Start date of the requested report period.
     * @param endDate    End date of the requested report period.
     * @param reportType Determines which metrics to calculate ("LOCATION_COMPARISON" or "STAFF_PERFORMANCE").
     * @return A list of either LocationReportRow or StaffReportRow objects.
     */
    public List<?> getFilteredReportData(String locationId, LocalDateTime startDate, LocalDateTime endDate, String reportType) {

        Duration duration = Duration.between(startDate, endDate);
        LocalDateTime previousPeriodStart = startDate.minus(duration);

        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        String startDateStr = startDate.format(dateFormatter);
        String endDateStr = endDate.format(dateFormatter);

        String locationName = locationRepository.getLocationOptions().stream()
                .filter(loc -> loc.id().equals(locationId))
                .map(LocationBriefResponse::address)
                .findFirst()
                .orElse(locationId);

        List<Report> currEvents = reportRepository.getReportsByLocationAndDateRange(locationId, startDate, endDate);
        List<Report> prevEvents = reportRepository.getReportsByLocationAndDateRange(locationId, previousPeriodStart, startDate.minusSeconds(1));

        if ("LOCATION_COMPARISON".equalsIgnoreCase(reportType)) {

            LocationMetrics curr = calculateLocationMetrics(currEvents);
            LocationMetrics prev = calculateLocationMetrics(prevEvents);

            LocationReportRow row = new LocationReportRow(
                    locationName,
                    startDateStr,
                    endDateStr,
                    curr.ordersProcessed,
                    formatDelta(calculateDelta(curr.ordersProcessed, prev.ordersProcessed)),
                    String.format(Locale.US, "%.1f", curr.avgCuisineFeedback),
                    curr.minCuisineFeedback,
                    formatDelta(calculateDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback)),
                    curr.revenue,
                    formatDelta(calculateDelta(curr.revenue, prev.revenue))
            );

            return List.of(row);

        } else if ("STAFF_PERFORMANCE".equalsIgnoreCase(reportType)) {

            Map<String, StaffMetrics> currStaffMap = calculateStaffMetrics(currEvents);
            Map<String, StaffMetrics> prevStaffMap = calculateStaffMetrics(prevEvents);

            return currStaffMap.entrySet().stream().map(entry -> {
                String waiterId = entry.getKey();
                StaffMetrics curr = entry.getValue();
                StaffMetrics prev = prevStaffMap.getOrDefault(waiterId, new StaffMetrics(waiterId, curr.waiterName));

                return new StaffReportRow(
                        locationName,
                        curr.waiterName,
                        curr.waiterId,
                        startDateStr,
                        endDateStr,
                        curr.workedHours,
                        curr.ordersProcessed,
                        formatDelta(calculateDelta(curr.ordersProcessed, prev.ordersProcessed)),
                        String.format(Locale.US, "%.1f", curr.avgServiceFeedback),
                        curr.minServiceFeedback,
                        formatDelta(calculateDelta(curr.avgServiceFeedback, prev.avgServiceFeedback))
                );
            }).toList();

        } else {
            throw new IllegalArgumentException("Unknown report type: " + reportType);
        }
    }

    /**
     * Aggregates raw events into overall performance metrics for a specific restaurant location.
     * <p>
     * How it works:
     * - Counts RESERVATION events to determine the total number of processed orders.
     * - Filters ORDER events to calculate total revenue, and average/minimum cuisine feedback.
     *
     * @param events List of raw reports (events) fetched from the database.
     * @return A LocationMetrics object containing the aggregated values.
     */
    private LocationMetrics calculateLocationMetrics(List<Report> events) {
        LocationMetrics metrics = new LocationMetrics();

        List<Report> reservations = events.stream().filter(e -> e.reportType() == ReportType.RESERVATION).toList();
        metrics.ordersProcessed = reservations.size();

        List<Report> orders = events.stream().filter(e -> e.reportType() == ReportType.ORDER).toList();
        metrics.revenue = orders.stream().filter(e -> e.orderSum() != null).mapToDouble(Report::orderSum).sum();
        metrics.avgCuisineFeedback = orders.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).average().orElse(0.0);
        metrics.minCuisineFeedback = orders.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).min().orElse(0);

        return metrics;
    }

    /**
     * Aggregates raw events into performance metrics grouped by individual staff members (waiters).
     * <p>
     * How it works:
     * - Groups events by waiterId (email).
     * - For each waiter, calculates total worked hours by summing reservation durations.
     * - Filters RESERVATION events to determine the number of processed orders and service feedback (average/min).
     *
     * @param events List of raw reports (events) fetched from the database.
     * @return A Map where the key is the waiterId and the value is their corresponding StaffMetrics object.
     */
    private Map<String, StaffMetrics> calculateStaffMetrics(List<Report> events) {
        Map<String, List<Report>> eventsByWaiter = events.stream()
                .filter(e -> !e.waiterId().isBlank())
                .collect(Collectors.groupingBy(Report::waiterId));

        return eventsByWaiter.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                entry -> {
                    String waiterId = entry.getKey();
                    List<Report> waiterEvents = entry.getValue();
                    String waiterName = waiterEvents.get(0).waiterName();

                    StaffMetrics metrics = new StaffMetrics(waiterId, waiterName);

                    int totalMinutes = waiterEvents.stream().filter(e -> e.reservationDuration() != null).mapToInt(Report::reservationDuration).sum();
                    metrics.workedHours = totalMinutes / 60;

                    List<Report> reservations = waiterEvents.stream().filter(e -> e.reportType() == ReportType.RESERVATION).toList();
                    metrics.ordersProcessed = reservations.size();
                    metrics.avgServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).average().orElse(0.0);
                    metrics.minServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).min().orElse(0);

                    return metrics;
                }
        ));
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
    private double calculateDelta(double current, double previous) {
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
    private String formatDelta(double delta) {
        long rounded = Math.round(delta);
        if (rounded > 0) return "+" + rounded + "%";
        if (rounded < 0) return rounded + "%";
        return "0%";
    }

    // PUBLIC METRICS CLASSES

    public static class StaffMetrics {
        public String waiterId;
        public String waiterName;
        public int workedHours = 0;
        public int ordersProcessed = 0;
        public double avgServiceFeedback = 0.0;
        public int minServiceFeedback = 0;

        public StaffMetrics(String waiterId, String waiterName) {
            this.waiterId = waiterId;
            this.waiterName = waiterName;
        }
    }

    public static class LocationMetrics {
        public int ordersProcessed = 0;
        public double avgCuisineFeedback = 0.0;
        public int minCuisineFeedback = 0;
        public double revenue = 0.0;
    }
}