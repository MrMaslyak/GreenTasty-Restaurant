package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.LocationReportRow;
import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.StaffReportRow;
import com.restaurantbackendapp.model.enums.ReportType;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private S3Service s3Service;

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private LocationRepository locationRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService(s3Service, reportRepository, locationRepository);
    }

    // --- Date and Validation Tests ---

    @Test
    void shouldThrowExceptionWhenStartDateIsInTheFuture() {
        LocalDateTime startDate = LocalDateTime.now().plusDays(1);
        LocalDateTime endDate = LocalDateTime.now().plusDays(2);

        assertThrows(IllegalArgumentException.class, () ->
                reportService.generateCustomReport("loc-1", startDate, endDate, "EXCEL"));
    }

    @Test
    void shouldThrowExceptionWhenStartDateIsAfterEndDate() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(1);
        LocalDateTime endDate = LocalDateTime.now().minusDays(5);

        assertThrows(IllegalArgumentException.class, () ->
                reportService.getFilteredReportData("loc-1", startDate, endDate, "LOCATION_COMPARISON"));
    }

    @Test
    void shouldThrowExceptionWhenLocationIdIsNotFound() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        LocationBriefResponse loc = mock(LocationBriefResponse.class);
        when(loc.id()).thenReturn("loc-1");
        when(locationRepository.getLocationOptions()).thenReturn(List.of(loc));

        assertThrows(IllegalArgumentException.class, () ->
                reportService.getFilteredReportData("unknown-loc", startDate, endDate, "LOCATION_COMPARISON"));
    }

    @Test
    void shouldThrowExceptionWhenReportTypeIsUnknown() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        LocationBriefResponse loc = mock(LocationBriefResponse.class);
        when(loc.id()).thenReturn("loc-1");
        when(locationRepository.getLocationOptions()).thenReturn(List.of(loc));

        assertThrows(IllegalArgumentException.class, () ->
                reportService.getFilteredReportData("loc-1", startDate, endDate, "INVALID_TYPE"));
    }

    // --- Document Generation Tests (EXCEL, PDF, CSV) ---

    @Test
    void generateCustomReportShouldUploadToS3AndReturnUrlForPdf() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        setupMockLocationsAndReports();
        when(s3Service.uploadToS3(anyString(), any(byte[].class))).thenReturn("https://s3.aws.com/custom_report.pdf");

        // Requesting PDF format
        String url = reportService.generateCustomReport("loc-1", startDate, endDate, "PDF");

        assertEquals("https://s3.aws.com/custom_report.pdf", url);

        ArgumentCaptor<String> fileNameCaptor = ArgumentCaptor.forClass(String.class);
        verify(s3Service).uploadToS3(fileNameCaptor.capture(), any(byte[].class));
        assertTrue(fileNameCaptor.getValue().startsWith("custom_report"));
        assertTrue(fileNameCaptor.getValue().endsWith(".pdf")); // Verify it appended correct extension
    }

    @Test
    void generateWeeklyReportShouldGenerateAllFormatsSimultaneously() {
        setupMockLocationsAndReports();

        // Mocking S3 to return a dummy URL for each format upload
        when(s3Service.uploadToS3(anyString(), any(byte[].class))).thenReturn("dummy-url");

        Map<String, String> urls = reportService.generateWeeklyReport();

        assertNotNull(urls);
        assertTrue(urls.containsKey("excelUrl"));
        assertTrue(urls.containsKey("pdfUrl"));
        assertTrue(urls.containsKey("csvUrl"));

        ArgumentCaptor<String> fileNameCaptor = ArgumentCaptor.forClass(String.class);

        // S3 upload should be called exactly 3 times (once for each format)
        verify(s3Service, times(3)).uploadToS3(fileNameCaptor.capture(), any(byte[].class));

        List<String> uploadedFiles = fileNameCaptor.getAllValues();
        assertTrue(uploadedFiles.stream().anyMatch(f -> f.endsWith(".xlsx")));
        assertTrue(uploadedFiles.stream().anyMatch(f -> f.endsWith(".pdf")));
        assertTrue(uploadedFiles.stream().anyMatch(f -> f.endsWith(".csv")));
        assertTrue(uploadedFiles.stream().allMatch(f -> f.startsWith("weekly_report")));
    }

    // --- UI Filtered Data Tests (Metrics Logic) ---

    @Test
    void getFilteredReportDataShouldCalculateLocationComparisonCorrectly() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        setupMockLocationsAndReports();

        List<?> results = reportService.getFilteredReportData("loc-1", startDate, endDate, "LOCATION_COMPARISON");

        assertEquals(1, results.size());
        assertTrue(results.get(0) instanceof LocationReportRow);

        LocationReportRow row = (LocationReportRow) results.get(0);
        assertEquals("Main Street Restaurant", row.locationName());

        // 1 reservation = 1 order processed
        assertEquals(1, row.ordersProcessed());

        // 1 order with 50.0 sum
        assertEquals(50.0, row.revenue());

        // 1 order with rating 4
        assertEquals("4.0", row.avgCuisineFeedback());
        assertEquals(4, row.minCuisineFeedback());
    }

    @Test
    void getFilteredReportDataShouldCalculateStaffPerformanceCorrectly() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        setupMockLocationsAndReports();

        List<?> results = reportService.getFilteredReportData("loc-1", startDate, endDate, "STAFF_PERFORMANCE");

        assertEquals(1, results.size());
        assertTrue(results.get(0) instanceof StaffReportRow);

        StaffReportRow row = (StaffReportRow) results.get(0);
        assertEquals("Main Street Restaurant", row.locationName());
        assertEquals("Jane Doe", row.waiterName());
        assertEquals("waiter1", row.waiterEmail());

        // 1 reservation assigned to waiter
        assertEquals(1, row.ordersProcessed());
        assertEquals(1, row.ordersWithFeedback());
        assertEquals("100%", row.feedbackPercentage());
        assertEquals("5.0", row.avgServiceFeedback());
        assertEquals(5, row.minServiceFeedback());
    }

    @Test
    void getFilteredReportDataShouldProcessAllLocationsWhenIdIsAll() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);

        LocationBriefResponse loc1 = mock(LocationBriefResponse.class);
        when(loc1.id()).thenReturn("loc-1");
        when(loc1.address()).thenReturn("Location 1");

        LocationBriefResponse loc2 = mock(LocationBriefResponse.class);
        when(loc2.id()).thenReturn("loc-2");
        when(loc2.address()).thenReturn("Location 2");

        when(locationRepository.getLocationOptions()).thenReturn(List.of(loc1, loc2));
        when(reportRepository.getReportsByLocationAndDateRange(anyString(), any(), any())).thenReturn(Collections.emptyList());

        List<?> results = reportService.getFilteredReportData("ALL", startDate, endDate, "LOCATION_COMPARISON");

        assertEquals(2, results.size()); // One row for each location
    }

    // --- Helper Methods ---

    private void setupMockLocationsAndReports() {
        LocationBriefResponse loc = mock(LocationBriefResponse.class);
        when(loc.id()).thenReturn("loc-1");
        when(loc.address()).thenReturn("Main Street Restaurant");

        when(locationRepository.getLocationOptions()).thenReturn(List.of(loc));

        // Create some current period reports
        Report currentReservation = mock(Report.class);
        lenient().when(currentReservation.reportType()).thenReturn(ReportType.RESERVATION);
        lenient().when(currentReservation.waiterId()).thenReturn("waiter1");
        lenient().when(currentReservation.waiterName()).thenReturn("Jane Doe");
        lenient().when(currentReservation.feedbackRating()).thenReturn(5);

        Report currentOrder = mock(Report.class);
        lenient().when(currentOrder.reportType()).thenReturn(ReportType.ORDER);
        lenient().when(currentOrder.waiterId()).thenReturn("waiter1");
        lenient().when(currentOrder.waiterName()).thenReturn("Jane Doe");
        lenient().when(currentOrder.orderSum()).thenReturn(50.0);
        lenient().when(currentOrder.feedbackRating()).thenReturn(4);

        // Use lenient() here because different tests might call these differently
        // or with slightly different date calculations
        lenient().when(reportRepository.getReportsByLocationAndDateRange(eq("loc-1"), any(), any()))
                .thenReturn(List.of(currentReservation, currentOrder)) // First call (currEvents)
                .thenReturn(Collections.emptyList());                 // Second call (prevEvents)
    }
}