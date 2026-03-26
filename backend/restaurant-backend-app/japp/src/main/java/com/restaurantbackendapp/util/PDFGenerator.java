package com.restaurantbackendapp.util;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;

import java.io.ByteArrayOutputStream;
import java.util.List;

public class PDFGenerator {

    private PDFGenerator() {}

    public static byte[] generateMenuPdf(List<MenuItemsResponse> dishes) {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, outputStream);
            document.open();

            // Title
            Font titleFont = new Font(Font.FontFamily.HELVETICA, 24, Font.BOLD);
            Paragraph title = new Paragraph("Green & Tasty Menu", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(20);
            document.add(title);

            // Table with columns: Name, Price, Weight
            PdfPTable table = new PdfPTable(3);
            table.setWidthPercentage(100);
            table.setSpacingBefore(10);
            table.setWidths(new float[]{3f, 1f, 1f});

            // Header row
            Font headerFont = new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD);
            addTableHeader(table, headerFont, "Dish", "Price", "Weight");

            // Data rows
            Font cellFont = new Font(Font.FontFamily.HELVETICA, 11);
            for (MenuItemsResponse dish : dishes) {
                if (dish.isOnStop() != null && dish.isOnStop()) continue; // skip unavailable

                addTableCell(table, cellFont, dish.name() != null ? dish.name() : "-");
                addTableCell(table, cellFont, dish.price() != null ? "$" + dish.price() : "-");
                addTableCell(table, cellFont, dish.weight() != null ? dish.weight() + "g" : "-");
            }

            document.add(table);
            document.close();

            return outputStream.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF: " + e.getMessage(), e);
        }
    }

    private static void addTableHeader(PdfPTable table, Font font, String... headers) {
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setBackgroundColor(new BaseColor(34, 139, 34));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(8);
            table.addCell(cell);
        }
    }

    private static void addTableCell(PdfPTable table, Font font, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(6);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }
}