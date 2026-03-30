package com.restaurantbackendapp.util;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.restaurantbackendapp.service.ReportService;

import java.io.ByteArrayOutputStream;
import java.util.Locale;

public class PdfReportGenerator {

    private final String startDate;
    private final String endDate;

    private final PdfPTable locationTable;
    private final PdfPTable staffTable;

    private final Font headerFont;
    private final Font cellFont;

    public PdfReportGenerator(String startDate, String endDate) {
        this.startDate = startDate;
        this.endDate = endDate;

        this.headerFont = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD);
        this.cellFont = new Font(Font.FontFamily.HELVETICA, 11, Font.NORMAL);

        this.locationTable = new PdfPTable(10);
        this.locationTable.setWidthPercentage(100);
        String[] locHeaders = {
                "Location", "Report period start", "Report period end", "Orders processed within location",
                "Delta of orders processed to previous period (%)", "Average cuisine Feedback (1 to 5)",
                "Minimum cuisine Feedback (1 to 5)", "Delta of average cuisine Feedback (%)",
                "Revenue for orders (USD)", "Delta of revenue to previous period (%)"
        };
        addTableHeaders(this.locationTable, locHeaders);

        this.staffTable = new PdfPTable(13);
        this.staffTable.setWidthPercentage(100);
        String[] staffHeaders = {
                "Location", "Waiter", "Waiter's e-mail", "Report period start", "Report period end",
                "Waiter working hours", "Waiter Orders processed",
                "Orders with Feedback", "Percentage of Orders with Feedback (%)",
                "Delta of Waiter Orders processed (%)",
                "Average Service Feedback (1 to 5)", "Minimum Service Feedback (1 to 5)",
                "Delta of Average Service Feedback (%)"
        };
        addTableHeaders(this.staffTable, staffHeaders);
    }

    public void addLocationRow(String locationName, ReportService.LocationMetrics curr, ReportService.LocationMetrics prev) {
        addCell(locationTable, locationName);
        addCell(locationTable, startDate);
        addCell(locationTable, endDate);
        addCell(locationTable, String.valueOf(curr.ordersProcessed));
        addCell(locationTable, ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed));
        addCell(locationTable, String.format(Locale.US, "%.1f", curr.avgCuisineFeedback));
        addCell(locationTable, String.valueOf(curr.minCuisineFeedback));
        addCell(locationTable, ReportUtils.getFormattedDelta(curr.avgCuisineFeedback, prev.avgCuisineFeedback));
        addCell(locationTable, String.format(Locale.US, "%.2f", curr.revenue));
        addCell(locationTable, ReportUtils.getFormattedDelta(curr.revenue, prev.revenue));
    }

    public void addStaffRow(String locationName, ReportService.StaffMetrics curr, ReportService.StaffMetrics prev) {
        addCell(staffTable, locationName);
        addCell(staffTable, curr.waiterName);
        addCell(staffTable, curr.waiterId);
        addCell(staffTable, startDate);
        addCell(staffTable, endDate);
        addCell(staffTable, String.valueOf(curr.workedHours));
        addCell(staffTable, String.valueOf(curr.ordersProcessed));
        addCell(staffTable, String.valueOf(curr.ordersWithFeedback));
        addCell(staffTable, String.format(Locale.US, "%.0f%%", curr.feedbackPercentage));
        addCell(staffTable, ReportUtils.getFormattedDelta(curr.ordersProcessed, prev.ordersProcessed));
        addCell(staffTable, String.format(Locale.US, "%.1f", curr.avgServiceFeedback));
        addCell(staffTable, String.valueOf(curr.minServiceFeedback));
        addCell(staffTable, ReportUtils.getFormattedDelta(curr.avgServiceFeedback, prev.avgServiceFeedback));
    }

    public byte[] generatePdfBytes() {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4.rotate(), 20, 20, 30, 30);
            PdfWriter.getInstance(document, outputStream);
            document.open();

            Font titleFont = new Font(Font.FontFamily.HELVETICA, 16, Font.BOLD);
            Paragraph locTitle = new Paragraph("Location Comparison Report", titleFont);
            locTitle.setAlignment(Element.ALIGN_CENTER);
            locTitle.setSpacingAfter(15);
            document.add(locTitle);
            document.add(locationTable);

            document.newPage();

            Paragraph staffTitle = new Paragraph("Staff Performance Report", titleFont);
            staffTitle.setAlignment(Element.ALIGN_CENTER);
            staffTitle.setSpacingAfter(15);
            document.add(staffTitle);
            document.add(staffTable);

            document.close();
            return outputStream.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF report: " + e.getMessage(), e);
        }
    }

    private void addTableHeaders(PdfPTable table, String[] headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, headerFont));
            cell.setBackgroundColor(new BaseColor(230, 230, 230)); // Світло-сірий фон, як в Excel
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private void addCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "-", cellFont));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(4);
        table.addCell(cell);
    }
}