package com.restaurantbackendapp.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.SendRawEmailRequest;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SesServiceTest {

    @Mock
    private SesClient sesClient;

    private SesService sesService;

    @BeforeEach
    void setUp() {
        sesService = new SesService(sesClient);
    }

    @Test
    @DisplayName("Should construct a valid raw MIME email with attachment and send via SES")
    void sendReportEmailShouldConstructCorrectMimeMessage() {
        String recipient = "manager@restaurant.com";
        String fileKey = "reports/weekly_stats.xlsx";
        byte[] fileBytes = "fake-excel-content".getBytes(StandardCharsets.UTF_8);
        String expectedEncodedFile = Base64.getEncoder().encodeToString(fileBytes);

        // Створюємо мапу з одним файлом
        Map<String, byte[]> reports = Map.of(fileKey, fileBytes);

        // Викликаємо оновлений метод
        sesService.sendReportEmail(recipient, reports);

        ArgumentCaptor<SendRawEmailRequest> requestCaptor = ArgumentCaptor.forClass(SendRawEmailRequest.class);
        verify(sesClient).sendRawEmail(requestCaptor.capture());

        SendRawEmailRequest capturedRequest = requestCaptor.getValue();
        String rawContent = capturedRequest.rawMessage().data().asUtf8String();

        assertTrue(rawContent.contains("To: " + recipient));
        assertTrue(rawContent.contains("Subject: =?UTF-8?B?")); // Encoded subject
        assertTrue(rawContent.contains("Content-Type: multipart/mixed;"));

        // Оновлена перевірка на основі нової логіки HTML-листа (в SesService)
        assertTrue(rawContent.contains("Weekly Performance Report"));
        assertTrue(rawContent.contains("weekly_stats.xlsx"));

        assertTrue(rawContent.contains("Content-Disposition: attachment; filename=\"weekly_stats.xlsx\""));
        assertTrue(rawContent.contains(expectedEncodedFile));

        assertTrue(rawContent.contains("--Boundary_"));
    }

    @Test
    @DisplayName("Should correctly extract filename from a deep S3 key path")
    void sendReportEmailShouldExtractFileNameCorrectly() {
        String deepKey = "2026/march/reports/financial_summary.xlsx";
        byte[] dummyBytes = new byte[]{0};

        // Передаємо параметри у вигляді Map
        Map<String, byte[]> reports = Map.of(deepKey, dummyBytes);

        sesService.sendReportEmail("test@test.com", reports);

        ArgumentCaptor<SendRawEmailRequest> requestCaptor = ArgumentCaptor.forClass(SendRawEmailRequest.class);
        verify(sesClient).sendRawEmail(requestCaptor.capture());

        String rawContent = requestCaptor.getValue().rawMessage().data().asUtf8String();
        assertTrue(rawContent.contains("filename=\"financial_summary.xlsx\""));
        assertTrue(rawContent.contains("financial_summary.xlsx</strong>"));
    }
}