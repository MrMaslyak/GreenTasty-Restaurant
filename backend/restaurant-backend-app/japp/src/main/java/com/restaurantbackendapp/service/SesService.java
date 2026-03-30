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

                // HTML частина
                .append("--").append(boundary).append("\n")
                .append("Content-Type: text/html; charset=UTF-8\n\n")
                .append(htmlBody).append("\n\n");

        // кожен файл — окрема MIME частина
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

        StringBuilder whatsInside = new StringBuilder();
        if (hasWeekly) whatsInside.append(resolveWhatsInside("report.xlsx"));
        if (hasCustom) whatsInside.append(resolveWhatsInside("report.csv"));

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

    private static String resolveWhatsInside(String fileName) {
            String ext   = getExtension(fileName);
            String items = switch (ext) {
                case "xlsx" -> "<li>📊 Sales & revenue data</li>" +
                        "<li>👥 Covers & occupancy rate</li>" +
                        "<li>🍕 Top-selling items</li>" +
                        "<li>💰 Formatted tables & charts</li>";
                case "pdf"  -> "<li>📄 Formatted printable report</li>" +
                        "<li>🖨️ Ready for printing or sharing</li>" +
                        "<li>🔒 Read-only document</li>";
                case "csv"  -> "<li>📋 Raw data export</li>" +
                        "<li>🔧 Compatible with Excel, Google Sheets</li>" +
                        "<li>📥 Ready for further processing</li>";
                default     -> "<li>📁 Report file attached</li>";
            };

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

    private static String resolveTitle(boolean weekly) {
            return weekly ? "Weekly Performance Report" : "Custom Report";
    }

    private static String resolveDescription(boolean weekly, String fileName) {
            return weekly
                    ? "Please find this week's <strong>automated performance report</strong> attached. " +
                    "It covers sales figures, occupancy, and key metrics for the past 7 days."
                    : "Please find the requested <strong>custom report</strong> — <em>" + fileName + "</em> — attached. " +
                    "This report was generated on demand and may cover a custom date range or specific data segments.";
    }

    private static String resolveBadge(boolean weekly) {
            return weekly ? "#27ae60" : "#e67e22";
    }

    private static String resolveBadgeLabel(boolean weekly) {
            return weekly ? "WEEKLY" : "CUSTOM";
    }
}
