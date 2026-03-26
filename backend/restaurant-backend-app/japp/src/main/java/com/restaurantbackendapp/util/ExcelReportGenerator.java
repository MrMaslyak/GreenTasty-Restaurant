package com.restaurantbackendapp.util;

import com.restaurantbackendapp.service.ReportService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class ExcelReportGenerator {

    private final Workbook workbook;
    private final Sheet staffSheet;
    private final Sheet locationSheet;
    private final String startDate;
    private final String endDate;
    private final CellStyle dataStyle;

    private int staffRowIdx = 1;
    private int locRowIdx = 1;

    public ExcelReportGenerator(String startDate, String endDate) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.workbook = new XSSFWorkbook();
        this.dataStyle = createDataStyle(workbook);

        CellStyle headerStyle = createHeaderStyle(workbook);

        this.staffSheet = workbook.createSheet("Staff Performance");
        String[] staffHeaders = {
                "Location", "Waiter", "Waiter's e-mail", "Report period start", "Report period end",
                "Waiter working hours", "Waiter Orders processed",
                "Orders with Feedback", "Percentage of Orders with Feedback (%)",
                "Delta of Waiter Orders processed to previous period in %",
                "Average Service Feedback Waiter (1 to 5)", "Minimum Service Feedback Waiter (1 to 5)",
                "Delta of Average Service Feedback Waiter to previous period in %"
        };
        createHeaderRow(this.staffSheet, headerStyle, staffHeaders);

        this.locationSheet = workbook.createSheet("Location Comparison");
        String[] locHeaders = {
                "Location", "Report period start", "Report period end", "Orders processed within location",
                "Delta of orders processed within location to previous period (in %).", "Average cuisine Feedback by Restaurant location (1 to 5)",
                "Minimum cuisine Feedback by Restaurant location (1 to 5)", "Delta of average cuisine Feedback by Restaurant location to previous period (in %).",
                "Revenue for orders within reported period (USD)", "Delta of revenue for orders to previous period %"
        };
        createHeaderRow(this.locationSheet, headerStyle, locHeaders);
    }

    public void addLocationRow(String locationName, ReportService.LocationMetrics curr, ReportService.LocationMetrics prev) {
        Row row = locationSheet.createRow(locRowIdx++);
        row.createCell(0).setCellValue(locationName);
        row.createCell(1).setCellValue(startDate);
        row.createCell(2).setCellValue(endDate);
        row.createCell(3).setCellValue(curr.ordersProcessed);
        row.createCell(4).setCellValue(ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed));
        row.createCell(5).setCellValue(String.format(java.util.Locale.US, "%.1f", curr.avgCuisineFeedback));
        row.createCell(6).setCellValue(curr.minCuisineFeedback);
        row.createCell(7).setCellValue(ReportUtils.getFormattedDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback));
        row.createCell(8).setCellValue(curr.revenue);
        row.createCell(9).setCellValue(ReportUtils.getFormattedDelta(curr.revenue, prev.revenue));

        applyStyleToRow(row);
    }

    public void addStaffRow(String locationName, ReportService.StaffMetrics curr, ReportService.StaffMetrics prev) {
        Row row = staffSheet.createRow(staffRowIdx++);
        row.createCell(0).setCellValue(locationName);
        row.createCell(1).setCellValue(curr.waiterName);
        row.createCell(2).setCellValue(curr.waiterId);
        row.createCell(3).setCellValue(startDate);
        row.createCell(4).setCellValue(endDate);
        row.createCell(5).setCellValue(curr.workedHours);
        row.createCell(6).setCellValue(curr.ordersProcessed);

        row.createCell(7).setCellValue(curr.ordersWithFeedback);
        row.createCell(8).setCellValue(String.format(java.util.Locale.US, "%.0f%%", curr.feedbackPercentage));

        row.createCell(9).setCellValue(ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed));
        row.createCell(10).setCellValue(String.format(java.util.Locale.US, "%.1f", curr.avgServiceFeedback));
        row.createCell(11).setCellValue(curr.minServiceFeedback);
        row.createCell(12).setCellValue(ReportUtils.getFormattedDelta(curr.avgServiceFeedback, prev.avgServiceFeedback));

        applyStyleToRow(row);
    }

    public byte[] generateExcelBytes() throws IOException {
        // Apply column widths for Wrap Text
        for (int i = 0; i < 13; i++) {
            if (i < 3) staffSheet.setColumnWidth(i, 256 * 25);
            else staffSheet.setColumnWidth(i, 256 * 14);
        }

        for (int i = 0; i < 10; i++) {
            if (i == 0) locationSheet.setColumnWidth(i, 256 * 30);
            else locationSheet.setColumnWidth(i, 256 * 14);
        }

        try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            workbook.write(bos);
            return bos.toByteArray();
        } finally {
            workbook.close(); // Prevent memory leaks
        }
    }

    // ==========================================
    // EXCEL STYLES AND MATH HELPERS
    // ==========================================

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
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.TOP);

        return style;
    }

    private CellStyle createDataStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private void createHeaderRow(Sheet sheet, CellStyle style, String[] headers) {
        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
    }

    private void applyStyleToRow(Row row) {
        for (int i = 0; i < row.getLastCellNum(); i++) {
            Cell cell = row.getCell(i);
            if (cell != null) {
                cell.setCellStyle(this.dataStyle);
            }
        }
    }


}