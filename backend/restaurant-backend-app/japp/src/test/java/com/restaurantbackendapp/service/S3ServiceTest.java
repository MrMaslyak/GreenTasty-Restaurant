package com.restaurantbackendapp.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ServiceTest {

    @Mock
    private S3Client s3Client;

    private S3Service s3Service;

    @BeforeEach
    void setUp() {
        s3Service = new S3Service(s3Client);
    }

    @Test
    @DisplayName("Should upload PDF with correct content type and return public URL")
    void uploadPdfShouldCallS3WithCorrectParams() {
        String key = "static/menu.pdf";
        byte[] content = "pdf-content".getBytes();

        String result = s3Service.uploadPdf(key, content);

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));

        PutObjectRequest request = requestCaptor.getValue();
        assertEquals(key, request.key());
        assertEquals("application/pdf", request.contentType());
        assertEquals("https://null.s3.amazonaws.com/static/menu.pdf", result);
    }

    @Test
    @DisplayName("Should upload Excel report to the reports/ folder with correct content type")
    void uploadToS3ShouldPrefixKeyWithReports() {
        String fileName = "weekly_report.xlsx";
        byte[] content = new byte[]{1, 2, 3};

        String result = s3Service.uploadToS3(fileName, content);

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));

        PutObjectRequest request = requestCaptor.getValue();
        assertEquals("reports/weekly_report.xlsx", request.key());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", request.contentType());
        assertEquals("https://null.s3.amazonaws.com/reports/weekly_report.xlsx", result);
    }

    @Test
    @DisplayName("Should download bytes from S3 successfully")
    @SuppressWarnings("unchecked")
    void downloadFromS3ShouldReturnByteArray() {
        String fileName = "data.txt";
        byte[] expectedContent = "hello s3".getBytes();

        ResponseBytes<GetObjectResponse> responseBytes = mock(ResponseBytes.class);
        when(responseBytes.asByteArray()).thenReturn(expectedContent);

        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(responseBytes);

        byte[] actualContent = s3Service.downloadFromS3(fileName);

        assertArrayEquals(expectedContent, actualContent);

        ArgumentCaptor<GetObjectRequest> requestCaptor = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(s3Client).getObjectAsBytes(requestCaptor.capture());
        assertEquals(fileName, requestCaptor.getValue().key());
    }
}
