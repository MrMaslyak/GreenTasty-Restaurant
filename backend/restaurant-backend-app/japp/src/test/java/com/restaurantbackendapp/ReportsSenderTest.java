package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.service.ReportService;
import com.restaurantbackendapp.service.S3Service;
import com.restaurantbackendapp.service.SesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportsSenderTest {

    @Mock
    private ReportService reportService;

    @Mock
    private SesService sesService;

    @Mock
    private S3Service s3Service;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private ReportsSender reportsSender;

    @BeforeEach
    void setUp() {
        reportsSender = new ReportsSender(reportService, sesService, s3Service);
        when(context.getLogger()).thenReturn(logger);
    }

    @SuppressWarnings("unchecked")
    @Test
    void handleRequestShouldDownloadAvailableReportsAndSendEmail() {
        when(reportService.generateWeeklyReport()).thenReturn(Map.of(
                "excelUrl", "s3://bucket/reports/weekly_report.xlsx",
                "pdfUrl", "s3://bucket/reports/weekly_report.pdf"
        ));
        byte[] excel = new byte[]{1, 2};
        byte[] pdf = new byte[]{3, 4};
        when(s3Service.downloadFromS3("reports/weekly_report.xlsx")).thenReturn(excel);
        when(s3Service.downloadFromS3("reports/weekly_report.pdf")).thenReturn(pdf);

        Void result = reportsSender.handleRequest(new Object(), context);

        assertNull(result);
        verify(s3Service).downloadFromS3("reports/weekly_report.xlsx");
        verify(s3Service).downloadFromS3("reports/weekly_report.pdf");
        verify(s3Service, never()).downloadFromS3("reports/weekly_report.csv");

        ArgumentCaptor<Map<String, byte[]>> attachmentsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(sesService).sendReportEmail(eq(System.getenv("MANAGER_EMAIL")), attachmentsCaptor.capture());
        Map<String, byte[]> attachments = attachmentsCaptor.getValue();

        assertArrayEquals(excel, attachments.get("weekly_report.xlsx"));
        assertArrayEquals(pdf, attachments.get("weekly_report.pdf"));
        assertEquals(2, attachments.size());
        verify(logger).log(contains("Report email with attachments sent successfully"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void handleRequestShouldIncludeCsvAttachmentWhenCsvReportExists() {
        when(reportService.generateWeeklyReport()).thenReturn(Map.of("csvUrl", "s3://bucket/reports/weekly_report.csv"));
        byte[] csv = new byte[]{9, 8, 7};
        when(s3Service.downloadFromS3("reports/weekly_report.csv")).thenReturn(csv);

        reportsSender.handleRequest(new Object(), context);

        ArgumentCaptor<Map<String, byte[]>> attachmentsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(sesService).sendReportEmail(eq(System.getenv("MANAGER_EMAIL")), attachmentsCaptor.capture());
        Map<String, byte[]> attachments = attachmentsCaptor.getValue();

        assertEquals(1, attachments.size());
        assertArrayEquals(csv, attachments.get("weekly_report.csv"));
    }

    @Test
    void handleRequestShouldLogAndRethrowWhenGenerationFails() {
        when(reportService.generateWeeklyReport()).thenThrow(new IllegalStateException("generation failed"));

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> reportsSender.handleRequest(new Object(), context));

        assertInstanceOf(IllegalStateException.class, thrown.getCause());
        verify(logger).log("Error during report generation or email sending: generation failed");
        verifyNoInteractions(sesService);
    }
}
