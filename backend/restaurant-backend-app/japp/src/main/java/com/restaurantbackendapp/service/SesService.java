package com.restaurantbackendapp.service;

import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.RawMessage;
import software.amazon.awssdk.services.ses.model.SendRawEmailRequest;

import javax.inject.Inject;
import java.util.Base64;
import java.util.UUID;

public class SesService {

    private final SesClient sesClient;
    private final String senderEmail;

    @Inject
    public SesService(SesClient sesClient) {
        this.sesClient = sesClient;
        this.senderEmail = System.getenv("SES_SENDER_EMAIL");
    }

    public void sendReportEmail(String recipient, String fileKey, byte[] fileBytes) {
        String fileName = fileKey.substring(fileKey.lastIndexOf("/") + 1);
        String boundary = "Boundary_" + UUID.randomUUID();
        String encoded = Base64.getEncoder().encodeToString(fileBytes);

        String raw =
                "From: Restaurant Reports <" + senderEmail + ">\n" +
                        "To: " + recipient + "\n" +
                        "Subject: =?UTF-8?B?" + Base64.getEncoder().encodeToString(("Restaurant Report: " + fileName).getBytes()) + "?=\n" +
                        "MIME-Version: 1.0\n" +
                        "Content-Type: multipart/mixed; boundary=\"" + boundary + "\"\n\n" +

                        "--" + boundary + "\n" +
                        "Content-Type: text/html; charset=UTF-8\n\n" +
                        "<html><body style=\"font-family: Arial, sans-serif; color: #333;\">" +
                        "<h2 style=\"color: #2c3e50;\">📊 Restaurant Performance Report</h2>" +
                        "<p>Hello,</p>" +
                        "<p>Please find the <strong>automated restaurant report</strong> attached to this email.</p>" +
                        "<table style=\"border-collapse: collapse; margin: 20px 0;\">" +
                        "  <tr><td style=\"padding: 8px; color: #666;\">📁 File:</td><td style=\"padding: 8px;\"><strong>" + fileName + "</strong></td></tr>" +
                        "  <tr><td style=\"padding: 8px; color: #666;\">📅 Generated:</td><td style=\"padding: 8px;\">" + java.time.LocalDate.now() + "</td></tr>" +
                        "</table>" +
                        "<p style=\"color: #666; font-size: 12px;\">This is an automated message. Please do not reply to this email.</p>" +
                        "<hr style=\"border: none; border-top: 1px solid #eee;\"/>" +
                        "<p style=\"color: #999; font-size: 11px;\">© " + java.time.Year.now() + " Restaurant Management System</p>" +
                        "</body></html>\n\n" +

                        "--" + boundary + "\n" +
                        "Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\n" +
                        "Content-Transfer-Encoding: base64\n" +
                        "Content-Disposition: attachment; filename=\"" + fileName + "\"\n\n" +
                        encoded + "\n" +
                        "--" + boundary + "--";

        sesClient.sendRawEmail(SendRawEmailRequest.builder()
                .rawMessage(RawMessage.builder()
                        .data(SdkBytes.fromUtf8String(raw))
                        .build())
                .build());
    }
}