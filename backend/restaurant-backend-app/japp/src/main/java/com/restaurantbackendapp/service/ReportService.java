package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReportRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.inject.Inject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class ReportService {

    private final S3Client s3Client;
    private final ReportRepository reportRepository;
    private final LocationRepository locationRepository;

    private final String reportsBucketName = "tm5-team-5-images-bucket-dev";

    @Inject
    public ReportService(S3Client s3Client, ReportRepository reportRepository, LocationRepository locationRepository) {
        this.s3Client = s3Client;
        this.reportRepository = reportRepository;
        this.locationRepository = locationRepository;
    }

    public void generateWeeklyReport() {
        System.out.println("Starting report generation with raw events aggregation...");

        // Define time periods using LocalDateTime ---
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime oneWeekAgo = now.minusDays(7);
        LocalDateTime twoWeeksAgo = now.minusDays(14);

        // Format dates for Excel display (e.g., "15.01.2026")
        DateTimeFormatter excelDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        String currentPeriodStartStr = oneWeekAgo.format(excelDateFormatter);
        String currentPeriodEndStr = now.format(excelDateFormatter);

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {

            CellStyle headerStyle = createHeaderStyle(workbook);

            Sheet staffSheet = workbook.createSheet("Staff Performance");
            createStaffHeaderRow(staffSheet, headerStyle);

            Sheet locationSheet = workbook.createSheet("Location Comparison");
            createLocationHeaderRow(locationSheet, headerStyle);

            int staffRowIdx = 1;
            int locRowIdx = 1;

            List<LocationBriefResponse> locations = locationRepository.getLocationOptions();

            for (LocationBriefResponse loc : locations) {
                String locationId = loc.id();
                String locationName = loc.address();

                // Fetch raw events from DynamoDB for the current and previous weeks
                List<Report> currEvents = reportRepository.getReportsByLocationAndDateRange(locationId, oneWeekAgo, now);
                List<Report> prevEvents = reportRepository.getReportsByLocationAndDateRange(locationId, twoWeeksAgo, oneWeekAgo);

                // Aggregate Location Data ---
                LocationMetrics currLocMetrics = calculateLocationMetrics(currEvents);
                LocationMetrics prevLocMetrics = calculateLocationMetrics(prevEvents);

                if (currLocMetrics.ordersProcessed > 0 || prevLocMetrics.ordersProcessed > 0) {
                    fillLocationRow(locationSheet, locRowIdx++, locationName,
                            currentPeriodStartStr, currentPeriodEndStr,
                            currLocMetrics, prevLocMetrics);
                }

                //Aggregate Staff Data ---
                Map<String, StaffMetrics> currStaffMetrics = calculateStaffMetrics(currEvents);
                Map<String, StaffMetrics> prevStaffMetrics = calculateStaffMetrics(prevEvents);

                for (Map.Entry<String, StaffMetrics> entry : currStaffMetrics.entrySet()) {
                    String waiterId = entry.getKey();
                    StaffMetrics currMetrics = entry.getValue();
                    StaffMetrics prevMetrics = prevStaffMetrics.getOrDefault(waiterId, new StaffMetrics(waiterId, currMetrics.waiterName));

                    fillStaffRow(staffSheet, staffRowIdx++, locationName,
                            currentPeriodStartStr, currentPeriodEndStr,
                            currMetrics, prevMetrics);
                }
            }

//            for (int i = 0; i < 11; i++) staffSheet.autoSizeColumn(i);
//            for (int i = 0; i < 10; i++) locationSheet.autoSizeColumn(i);

            for (int i = 0; i < 11; i++) {
                if (i < 3) {
                    staffSheet.setColumnWidth(i, 256 * 25);
                } else {
                    staffSheet.setColumnWidth(i, 256 * 14);
                }
            }

            for (int i = 0; i < 10; i++) {
                if (i == 0) {
                    locationSheet.setColumnWidth(i, 256 * 30);
                } else {
                    locationSheet.setColumnWidth(i, 256 * 14);
                }
            }

            workbook.write(bos);
            byte[] excelBytes = bos.toByteArray();

            String fileName = "weekly_report_" + now.format(DateTimeFormatter.ofPattern("yyyy_MM_dd")) + ".xlsx";
            uploadToS3(fileName, excelBytes);

            System.out.println("Weekly report successfully generated: " + fileName);

        } catch (IOException e) {
            System.err.println("Error generating Excel file: " + e.getMessage());
            throw new RuntimeException("Failed to generate Excel report", e);
        }
    }

    // ==========================================
    // AGGREGATION LOGIC (MATH)
    // ==========================================

    private LocationMetrics calculateLocationMetrics(List<Report> events) {
        LocationMetrics metrics = new LocationMetrics();

        // Location's processed orders are represented by RESERVATION events
        List<Report> reservations = events.stream().filter(e -> e.reportType() == ReportType.RESERVATION).toList();
        metrics.ordersProcessed = reservations.size();

        // Revenue and cuisine feedback are represented by ORDER events
        List<Report> orders = events.stream().filter(e -> e.reportType() == ReportType.ORDER).toList();
        metrics.revenue = orders.stream().filter(e -> e.orderSum() != null).mapToDouble(Report::orderSum).sum();
        metrics.avgCuisineFeedback = orders.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).average().orElse(0.0);
        metrics.minCuisineFeedback = orders.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).min().orElse(0);

        return metrics;
    }

    private Map<String, StaffMetrics> calculateStaffMetrics(List<Report> events) {
        // Group events by waiter's email (waiterId)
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

                    // Calculate total worked hours (sum of reservation durations in minutes / 60)
                    int totalMinutes = waiterEvents.stream().filter(e -> e.reservationDuration() != null).mapToInt(Report::reservationDuration).sum();
                    metrics.workedHours = totalMinutes / 60;

                    // Waiter's processed orders are represented by RESERVATION events, including service feedback
                    List<Report> reservations = waiterEvents.stream().filter(e -> e.reportType() == ReportType.RESERVATION).toList();
                    metrics.ordersProcessed = reservations.size();
                    metrics.avgServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).average().orElse(0.0);
                    metrics.minServiceFeedback = reservations.stream().filter(e -> e.feedbackRating() != null).mapToInt(Report::feedbackRating).min().orElse(0);

                    return metrics;
                }
        ));
    }

    // ==========================================
    // INTERNAL METRICS CLASSES
    // ==========================================

    private static class StaffMetrics {
        String waiterId;
        String waiterName;
        int workedHours = 0;
        int ordersProcessed = 0;
        double avgServiceFeedback = 0.0;
        int minServiceFeedback = 0;

        StaffMetrics(String waiterId, String waiterName) {
            this.waiterId = waiterId;
            this.waiterName = waiterName;
        }
    }

    private static class LocationMetrics {
        int ordersProcessed = 0;
        double avgCuisineFeedback = 0.0;
        int minCuisineFeedback = 0;
        double revenue = 0.0;
    }

    // ==========================================
    // EXCEL VISUALS AND ROW POPULATION
    // ==========================================

    private void fillStaffRow(Sheet sheet, int rowIndex, String locationName, String startDate, String endDate, StaffMetrics curr, StaffMetrics prev) {
        Row row = sheet.createRow(rowIndex);

        row.createCell(0).setCellValue(locationName);
        row.createCell(1).setCellValue(curr.waiterName);
        row.createCell(2).setCellValue(curr.waiterId);
        row.createCell(3).setCellValue(startDate);
        row.createCell(4).setCellValue(endDate);
        row.createCell(5).setCellValue(curr.workedHours);
        row.createCell(6).setCellValue(curr.ordersProcessed);
        row.createCell(7).setCellValue(formatDelta(calculateDelta(curr.ordersProcessed, prev.ordersProcessed)));
        row.createCell(8).setCellValue(String.format("%.1f", curr.avgServiceFeedback));
        row.createCell(9).setCellValue(curr.minServiceFeedback);
        row.createCell(10).setCellValue(formatDelta(calculateDelta(curr.avgServiceFeedback, prev.avgServiceFeedback)));
    }

    private void fillLocationRow(Sheet sheet, int rowIndex, String locationName, String startDate, String endDate, LocationMetrics curr, LocationMetrics prev) {
        Row row = sheet.createRow(rowIndex);

        row.createCell(0).setCellValue(locationName);
        row.createCell(1).setCellValue(startDate);
        row.createCell(2).setCellValue(endDate);
        row.createCell(3).setCellValue(curr.ordersProcessed);
        row.createCell(4).setCellValue(formatDelta(calculateDelta(curr.ordersProcessed, prev.ordersProcessed)));
        row.createCell(5).setCellValue(String.format("%.1f", curr.avgCuisineFeedback));
        row.createCell(6).setCellValue(curr.minCuisineFeedback);
        row.createCell(7).setCellValue(formatDelta(calculateDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback)));
        row.createCell(8).setCellValue(curr.revenue);
        row.createCell(9).setCellValue(formatDelta(calculateDelta(curr.revenue, prev.revenue)));
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setWrapText(true);
        return style;
    }

    private void createStaffHeaderRow(Sheet sheet, CellStyle style) {
        Row headerRow = sheet.createRow(0);
        String[] headers = {
                "Location", "Waiter", "Waiter's e-mail", "Report period start", "Report period end",
                "Waiter working hours", "Waiter Orders processed", "Delta of Waiter Orders processed to previous period in %",
                "Average Service Feedback Waiter (1 to 5)", "Minimum Service Feedback Waiter (1 to 5)", "Delta of Average Service Feedback Waiter to previous period in %"
        };
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
    }

    private void createLocationHeaderRow(Sheet sheet, CellStyle style) {
        Row headerRow = sheet.createRow(0);
        String[] headers = {
                "Location", "Report period start", "Report period end", "Orders processed within location",
                "Delta of orders processed within location to previous period (in %).", "Average cuisine Feedback by Restaurant location (1 to 5)",
                "Minimum cuisine Feedback by Restaurant location (1 to 5)", "Delta of average cuisine Feedback by Restaurant location to previous period (in %).",
                "Revenue for orders within reported period (USD)", "Delta of revenue for orders to previous period %"
        };
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
    }

    private double calculateDelta(double current, double previous) {
        if (previous == 0) return current > 0 ? 100.0 : 0.0;
        return ((current - previous) / previous) * 100.0;
    }

    private String formatDelta(double delta) {
        long rounded = Math.round(delta);
        if (rounded > 0) return "+" + rounded + "%";
        if (rounded < 0) return rounded + "%";
        return "0%";
    }

    private void uploadToS3(String fileName, byte[] fileBytes) {
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(reportsBucketName)
                .key("reports/" + fileName)
                .contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .build();
        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(fileBytes));
    }
}