package com.restaurantbackendapp.service;

import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.RawMessage;
import software.amazon.awssdk.services.ses.model.SendRawEmailRequest;

import javax.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class SesService {

    private final SesClient sesClient;
    private final String senderEmail;

    @Inject
    public SesService(SesClient sesClient) {
        this.sesClient = sesClient;
        this.senderEmail = System.getenv("SES_SENDER_EMAIL");
    }

    public void sendReportEmail(String recipient, Map<String, byte[]> reports) {
        if (reports == null || reports.isEmpty()) return;

        String boundary = "Boundary_" + UUID.randomUUID();

        boolean hasWeekly = reports.keySet().stream().anyMatch(k -> isWeekly(k));
        boolean hasCustom = reports.keySet().stream().anyMatch(k -> !isWeekly(k));
        String subject = hasWeekly && hasCustom ? "Weekly & Custom Reports"
                : hasWeekly ? "Weekly Reports"
                : "Custom Reports";

        String htmlBody = buildHtmlBody(hasWeekly, hasCustom, reports.keySet());

        StringBuilder raw = new StringBuilder();
        raw.append("From: Restaurant Reports <").append(senderEmail).append(">\n")
                .append("To: ").append(recipient).append("\n")
                .append("Subject: =?UTF-8?B?")
                .append(Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)))
                .append("?=\n")
                .append("MIME-Version: 1.0\n")
                .append("Content-Type: multipart/mixed; boundary=\"").append(boundary).append("\"\n\n")


                .append("--").append(boundary).append("\n")
                .append("Content-Type: text/html; charset=UTF-8\n\n")
                .append(htmlBody).append("\n\n");

        for (Map.Entry<String, byte[]> entry : reports.entrySet()) {
            String fileName   = entry.getKey().substring(entry.getKey().lastIndexOf("/") + 1);
            String encoded    = Base64.getEncoder().encodeToString(entry.getValue());
            String contentType = resolveContentType(fileName);

            raw.append("--").append(boundary).append("\n")
                    .append("Content-Type: ").append(contentType).append("\n")
                    .append("Content-Transfer-Encoding: base64\n")
                    .append("Content-Disposition: attachment; filename=\"").append(fileName).append("\"\n\n")
                    .append(encoded).append("\n");
        }

        raw.append("--").append(boundary).append("--");

        sesClient.sendRawEmail(SendRawEmailRequest.builder()
                .rawMessage(RawMessage.builder()
                        .data(SdkBytes.fromUtf8String(raw.toString()))
                        .build())
                .build());
    }

    private static String buildHtmlBody(boolean hasWeekly, boolean hasCustom, Set<String> allKeys) {
        boolean mixed = hasWeekly && hasCustom;

        String badge = mixed ? "#8e44ad" : (hasWeekly ? "#27ae60" : "#e67e22");
        String badgeLabel = mixed ? "WEEKLY & CUSTOM" : (hasWeekly ? "WEEKLY" : "CUSTOM");

        String whatsInside = resolveWhatsInside(hasWeekly, allKeys);

        StringBuilder fileRows = new StringBuilder();
        for (String key : allKeys) {
            String name = key.substring(key.lastIndexOf("/") + 1);
            fileRows.append("<tr>")
                    .append("<td style=\"padding: 12px 16px; color: #666;\">📁 File</td>")
                    .append("<td style=\"padding: 12px 16px;\"><strong>").append(name).append("</strong></td>")
                    .append("</tr>");
        }

        return "<html><body style=\"font-family: Arial, sans-serif; color: #333; max-width: 600px; margin: 0 auto;\">"
                + "<div style=\"background: linear-gradient(135deg, #2c3e50, #3498db); padding: 30px; border-radius: 8px 8px 0 0;\">"
                + "<h1 style=\"color: white; margin: 0; font-size: 24px;\">🍽️ Restaurant Management System</h1>"
                + "<p style=\"color: #bde0ff; margin: 8px 0 0;\">" + (mixed ? "Weekly & Custom Reports" : (hasWeekly ? "Weekly Performance Report" : "Custom Report")) + "</p>"
                + "</div>"
                + "<div style=\"background: #f9f9f9; padding: 30px; border: 1px solid #e0e0e0;\">"
                + "<p style=\"font-size: 16px;\">Hello,</p>"
                + "<p>" + (mixed ? "Please find the attached <strong>weekly and custom reports</strong>."
                : hasWeekly ? "Please find this week's <strong>automated performance report</strong> attached."
                : "Please find the requested <strong>custom report(s)</strong> attached.") + "</p>"
                + "<table style=\"border-collapse: collapse; width: 100%; margin: 20px 0;"
                + "background: white; border-radius: 6px; overflow: hidden; box-shadow: 0 1px 4px rgba(0,0,0,0.08);\">"
                + fileRows
                + "<tr style=\"background: #f0f4f8;\">"
                + "<td style=\"padding: 12px 16px; color: #666;\">📅 Generated</td>"
                + "<td style=\"padding: 12px 16px;\">" + java.time.LocalDate.now() + "</td>"
                + "</tr>"
                + "<tr>"
                + "<td style=\"padding: 12px 16px; color: #666;\">🏷️ Report type</td>"
                + "<td style=\"padding: 12px 16px;\">"
                + "<span style=\"background:" + badge + "; color: white; padding: 3px 10px;"
                + "border-radius: 12px; font-size: 12px; font-weight: bold;\">"
                + badgeLabel
                + "</span>"
                + "</td>"
                + "</tr>"
                + "</table>"
                + whatsInside
                + "<p style=\"color: #888; font-size: 12px; margin-top: 24px;\">This is an automated message. Please do not reply.</p>"
                + "</div>"
                + "<div style=\"background: #2c3e50; padding: 16px 30px; border-radius: 0 0 8px 8px; text-align: center;\">"
                + "<p style=\"color: #7f8c8d; font-size: 11px; margin: 0;\">© " + java.time.Year.now() + " Restaurant Management System · Automated Reporting</p>"
                + "</div>"
                + "</body></html>";
    }

    private static String resolveContentType(String fileName) {
            String ext = getExtension(fileName);
            return switch (ext) {
                case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
                case "pdf"  -> "application/pdf";
                case "csv"  -> "text/csv";
                default     -> "application/octet-stream";
            };
    }

    private static String resolveWhatsInside(boolean hasWeekly, Set <String> fileNames) {
        StringBuilder items = new StringBuilder();

        if(fileNames.isEmpty()) {
            return "<li>📁 No files attached</li>";
        }

        boolean hasXlsx = fileNames.stream().anyMatch(f -> f.contains("xlsx"));
        boolean hasPdf  = fileNames.stream().anyMatch(f -> f.contains("pdf"));
        boolean hasCsv  = fileNames.stream().anyMatch(f -> f.contains("csv"));

        items.append(
                "<li>📊 Waiter performance & location data</li>" +
                        "<li>👥 Covers per waiter & occupancy by location</li>" +
                        "<li>💰 Formatted tables & location comparison</li>");

        if (hasWeekly) {
            items.append(
                    "<li>📄 Formatted printable report</li>" +
                            "<li>🖨️ Ready for printing or sharing</li>" +
                            "<li>📋 Raw data export (CSV)</li>" +
                            "<li>🔧 Compatible with Excel, Google Sheets</li>" +
                            "<li>📥 Ready for further processing</li>" +
                            "<li>📁 3 files attached: PDF, XLSX, CSV</li>");
        } else if (hasXlsx) {
            items.append(
                    "<li>🔧 Compatible with Excel, Google Sheets</li>" +
                            "<li>📥 Ready for further processing</li>" +
                            "<li>📁 1 file attached: XLSX</li>");
        } else if (hasPdf) {
            items.append(
                    "<li>📄 Formatted printable report</li>" +
                            "<li>🖨️ Ready for printing or sharing</li>" +
                            "<li>📁 1 file attached: PDF</li>");
        } else if (hasCsv) {
            items.append(
                    "<li>📋 Raw data export (CSV)</li>" +
                            "<li>🔧 Compatible with Excel, Google Sheets</li>" +
                            "<li>📥 Ready for further processing</li>" +
                            "<li>📁 1 file attached: CSV</li>");
        }
        return "<div style=\"background: #eaf4fb; border-left: 4px solid #3498db;"
                    +      "padding: 14px 18px; border-radius: 4px; margin: 16px 0;\">"
                    +   "<p style=\"margin: 0 0 8px; font-weight: bold; color: #2c3e50;\">📌 What's inside:</p>"
                    +   "<ul style=\"margin: 0; padding-left: 20px; color: #555;\">" + items + "</ul>"
                    + "</div>";
    }

    private static String getExtension(String fileName) {
            if (fileName == null || !fileName.contains(".")) return "";
            return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
    }

    private static boolean isWeekly(String fileName) {
            return fileName != null && fileName.toLowerCase().contains("weekly");
    }
}
