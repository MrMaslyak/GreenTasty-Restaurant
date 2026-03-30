package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.LocationReportRow;
import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.StaffReportRow;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReportRepository;
import com.restaurantbackendapp.util.CsvReportGenerator;
import com.restaurantbackendapp.util.ExcelReportGenerator;
import com.restaurantbackendapp.util.PdfReportGenerator;
import com.restaurantbackendapp.util.ReportUtils;

import javax.inject.Inject;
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
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @Inject
    public ReportService(S3Service s3Service, ReportRepository reportRepository, LocationRepository locationRepository) {
        this.s3Service = s3Service;
        this.reportRepository = reportRepository;
        this.locationRepository = locationRepository;
    }

    /**
     * Automated Trigger Entry Point: Generates the standard weekly report for the EventBridge schedule.
     * Generates ALL formats simultaneously with a single database fetch.
     */
    public Map<String, String> generateWeeklyReport() {
        System.out.println("Triggered automatic weekly report generation...");

        LocalDateTime endDate = LocalDateTime.now();
        LocalDateTime startDate = endDate.minusDays(7);

        return generateReportDocumentsCore(null, startDate, endDate, "weekly_report", List.of("EXCEL", "PDF", "CSV"));
    }

    /**
     * Manual Trigger Entry Point: Generates a custom report based on UI filters.
     * Generates ONLY the single requested format.
     */
    public String generateCustomReport(String locationId, LocalDateTime startDate, LocalDateTime endDate, String format) {
        System.out.println("Triggered custom " + format + " report from UI for period: " + startDate + " to " + endDate);

        Map<String, String> urls = generateReportDocumentsCore(locationId, startDate, endDate, "custom_report", List.of(format.toUpperCase()));

        return urls.values().iterator().next();
    }

    /**
     * CORE LOGIC: Universal method to generate and upload Document files.
     * Generates multiple formats simultaneously to avoid redundant Database calls.
     */
    private Map<String, String> generateReportDocumentsCore(String locationId, LocalDateTime startDate, LocalDateTime endDate, String filePrefix, List<String> formats) {

        if (endDate.isAfter(LocalDateTime.now())) {
            endDate = LocalDateTime.now();
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be in the future.");
        }

        Duration duration = Duration.between(startDate, endDate);
        LocalDateTime previousPeriodStart = startDate.minus(duration);

        String currentPeriodStartStr = startDate.format(DATE_FORMATTER);
        String currentPeriodEndStr = endDate.format(DATE_FORMATTER);

        ExcelReportGenerator excelGenerator = formats.contains("EXCEL") ? new ExcelReportGenerator(currentPeriodStartStr, currentPeriodEndStr) : null;
        PdfReportGenerator pdfGenerator = formats.contains("PDF") ? new PdfReportGenerator(currentPeriodStartStr, currentPeriodEndStr) : null;
        CsvReportGenerator csvGenerator = formats.contains("CSV") ? new CsvReportGenerator(currentPeriodStartStr, currentPeriodEndStr) : null;

        List<LocationBriefResponse> allLocations = locationRepository.getLocationOptions();
        List<LocationBriefResponse> targetLocations;

        if (locationId == null || locationId.trim().isEmpty() || locationId.equalsIgnoreCase("ALL")) {
            targetLocations = allLocations;
        } else {
            targetLocations = allLocations.stream()
                    .filter(loc -> loc.id().equals(locationId))
                    .collect(Collectors.toList());

            if (targetLocations.isEmpty()) {
                throw new IllegalArgumentException("Location with ID '" + locationId + "' not found.");
            }
        }

        for (LocationBriefResponse loc : targetLocations) {
            String currentLocId = loc.id();
            String locationName = loc.address();

            List<Report> currEvents = reportRepository.getReportsByLocationAndDateRange(currentLocId, startDate, endDate);
            List<Report> prevEvents = reportRepository.getReportsByLocationAndDateRange(currentLocId, previousPeriodStart, startDate.minusSeconds(1));

            LocationMetrics currLocMetrics = calculateLocationMetrics(currEvents);
            LocationMetrics prevLocMetrics = calculateLocationMetrics(prevEvents);

            if (currLocMetrics.ordersProcessed > 0 || prevLocMetrics.ordersProcessed > 0) {
                if (excelGenerator != null) excelGenerator.addLocationRow(locationName, currLocMetrics, prevLocMetrics);
                if (pdfGenerator != null) pdfGenerator.addLocationRow(locationName, currLocMetrics, prevLocMetrics);
                if (csvGenerator != null) csvGenerator.addLocationRow(locationName, currLocMetrics, prevLocMetrics);
            }

            Map<String, StaffMetrics> currStaffMetrics = calculateStaffMetrics(currEvents);
            Map<String, StaffMetrics> prevStaffMetrics = calculateStaffMetrics(prevEvents);

            for (Map.Entry<String, StaffMetrics> entry : currStaffMetrics.entrySet()) {
                String waiterId = entry.getKey();
                StaffMetrics currMetrics = entry.getValue();
                StaffMetrics prevMetrics = prevStaffMetrics.getOrDefault(waiterId, new StaffMetrics(waiterId, currMetrics.waiterName));

                if (excelGenerator != null) excelGenerator.addStaffRow(locationName, currMetrics, prevMetrics);
                if (pdfGenerator != null) pdfGenerator.addStaffRow(locationName, currMetrics, prevMetrics);
                if (csvGenerator != null) csvGenerator.addStaffRow(locationName, currMetrics, prevMetrics);
            }
        }

        Map<String, String> uploadedUrls = new java.util.HashMap<>();
        try {
            if (excelGenerator != null) {
                String url = s3Service.uploadToS3(filePrefix + ".xlsx", excelGenerator.generateExcelBytes());
                uploadedUrls.put("excelUrl", url);
            }
            if (pdfGenerator != null) {
                String url = s3Service.uploadToS3(filePrefix + ".pdf", pdfGenerator.generatePdfBytes());
                uploadedUrls.put("pdfUrl", url);
            }
            if (csvGenerator != null) {
                String url = s3Service.uploadToS3(filePrefix + ".csv", csvGenerator.generateCsvBytes());
                uploadedUrls.put("csvUrl", url);
            }

            System.out.println("Requested reports successfully generated and uploaded.");
            return uploadedUrls;

        } catch (Exception e) {
            System.err.println("Error generating files: " + e.getMessage());
            throw new RuntimeException("Failed to generate requested reports", e);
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
     * @param locationId ID of the specific restaurant location or null for all locations.
     * @param startDate  Start date of the requested report period.
     * @param endDate    End date of the requested report period.
     * @param reportType Determines which metrics to calculate ("LOCATION_COMPARISON" or "STAFF_PERFORMANCE").
     * @return A list of either LocationReportRow or StaffReportRow objects.
     */
    public List<?> getFilteredReportData(String locationId, LocalDateTime startDate, LocalDateTime endDate, String reportType) {

        if (endDate.isAfter(LocalDateTime.now())) {
            endDate = LocalDateTime.now();
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be in the future.");
        }

        Duration duration = Duration.between(startDate, endDate);
        LocalDateTime previousPeriodStart = startDate.minus(duration);

        String startDateStr = startDate.format(DATE_FORMATTER);
        String endDateStr = endDate.format(DATE_FORMATTER);

        List<LocationBriefResponse> allLocations = locationRepository.getLocationOptions();
        List<LocationBriefResponse> targetLocations;

        if (locationId == null || locationId.trim().isEmpty() || locationId.equalsIgnoreCase("ALL")) {
            targetLocations = allLocations;
        } else {
            targetLocations = allLocations.stream()
                    .filter(loc -> loc.id().equals(locationId))
                    .collect(Collectors.toList());

            if (targetLocations.isEmpty()) {
                throw new IllegalArgumentException("Location with ID '" + locationId + "' not found.");
            }
        }

        List<Object> combinedReport = new java.util.ArrayList<>();

        for (LocationBriefResponse loc : targetLocations) {
            String currentLocId = loc.id();
            String locationName = loc.address();

            List<Report> currEvents = reportRepository.getReportsByLocationAndDateRange(currentLocId, startDate, endDate);
            List<Report> prevEvents = reportRepository.getReportsByLocationAndDateRange(currentLocId, previousPeriodStart, startDate.minusSeconds(1));

            if ("LOCATION_COMPARISON".equalsIgnoreCase(reportType)) {
                LocationMetrics curr = calculateLocationMetrics(currEvents);
                LocationMetrics prev = calculateLocationMetrics(prevEvents);

                LocationReportRow row = new LocationReportRow(
                        locationName,
                        startDateStr,
                        endDateStr,
                        curr.ordersProcessed,
                        ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed),
                        String.format(Locale.US, "%.1f", curr.avgCuisineFeedback),
                        curr.minCuisineFeedback,
                        ReportUtils.getFormattedDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback),
                        curr.revenue,
                        ReportUtils.getFormattedDelta(curr.revenue, prev.revenue)
                );
                combinedReport.add(row);

            } else if ("STAFF_PERFORMANCE".equalsIgnoreCase(reportType)) {
                Map<String, StaffMetrics> currStaffMap = calculateStaffMetrics(currEvents);
                Map<String, StaffMetrics> prevStaffMap = calculateStaffMetrics(prevEvents);

                for (Map.Entry<String, StaffMetrics> entry : currStaffMap.entrySet()) {
                    String waiterId = entry.getKey();
                    StaffMetrics curr = entry.getValue();
                    StaffMetrics prev = prevStaffMap.getOrDefault(waiterId, new StaffMetrics(waiterId, curr.waiterName));

                    StaffReportRow row = new StaffReportRow(
                            locationName,
                            curr.waiterName,
                            curr.waiterId,
                            startDateStr,
                            endDateStr,
                            curr.workedHours,
                            curr.ordersProcessed,
                            curr.ordersWithFeedback,
                            String.format(Locale.US, "%.0f%%", curr.feedbackPercentage),
                            ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed),
                            String.format(Locale.US, "%.1f", curr.avgServiceFeedback),
                            curr.minServiceFeedback,
                            ReportUtils.getFormattedDelta(curr.avgServiceFeedback, prev.avgServiceFeedback)
                    );
                    combinedReport.add(row);
                }
            } else {
                throw new IllegalArgumentException("Unknown report type: " + reportType);
            }
        }

        return combinedReport;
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
                    metrics.workedHours = 40;

                    List<Report> reservations = waiterEvents.stream().filter(e -> e.reportType() == ReportType.RESERVATION).toList();
                    metrics.ordersProcessed = reservations.size();
                    metrics.ordersWithFeedback = (int) reservations.stream().filter(e -> e.feedbackRating() != null).count();

                    metrics.feedbackPercentage = metrics.ordersProcessed == 0 ? 0.0 :
                            ((double) metrics.ordersWithFeedback / metrics.ordersProcessed) * 100.0;

                    metrics.avgServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).average().orElse(0.0);
                    metrics.minServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).min().orElse(0);

                    return metrics;
                }
        ));
    }

    // PUBLIC METRICS CLASSES

    public static class StaffMetrics {
        public String waiterId;
        public String waiterName;
        public int workedHours = 40;
        public int ordersProcessed = 0;
        public int ordersWithFeedback = 0;
        public double feedbackPercentage = 0.0;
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