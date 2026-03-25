package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.Report;
import com.restaurantbackendapp.model.enums.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutRequest;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDb;

    private ReportRepository reportRepository;

    @BeforeEach
    void setUp() {
        reportRepository = new ReportRepository(dynamoDb, "test");
    }

    @Test
    void saveBatchShouldWriteAllReportsInSingleRequestWhenUnderLimit() {
        when(dynamoDb.batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class)))
                .thenReturn(BatchWriteItemResponse.builder().build());

        reportRepository.saveBatch(List.of(report("loc-1", ReportType.RESERVATION), report("loc-1", ReportType.ORDER)));

        ArgumentCaptor<BatchWriteItemRequest> requestCaptor = ArgumentCaptor.forClass(BatchWriteItemRequest.class);
        verify(dynamoDb).batchWriteItem(requestCaptor.capture());

        BatchWriteItemRequest request = requestCaptor.getValue();
        List<WriteRequest> writes = request.requestItems().get("test-Reports");
        assertEquals(2, writes.size());
        assertEquals("loc-1", writes.get(0).putRequest().item().get("locationId").s());
        assertEquals("RESERVATION", writes.get(0).putRequest().item().get("reportType").s());
        assertEquals("ORDER", writes.get(1).putRequest().item().get("reportType").s());
    }

    @Test
    void saveBatchShouldRetryUnprocessedItems() {
        WriteRequest pendingWrite = WriteRequest.builder()
                .putRequest(PutRequest.builder().item(Map.of(
                        "locationId", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("loc-1").build(),
                        "timestamp", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("2026-03-19T13:30:00").build(),
                        "waiterId", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("waiter@example.com").build(),
                        "waiterName", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("Jane Doe").build(),
                        "reportType", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("ORDER").build()
                )).build())
                .build();

        when(dynamoDb.batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class)))
                .thenReturn(BatchWriteItemResponse.builder()
                        .unprocessedItems(Map.of("test-Reports", List.of(pendingWrite)))
                        .build())
                .thenReturn(BatchWriteItemResponse.builder().build());

        reportRepository.saveBatch(List.of(report("loc-1", ReportType.ORDER)));

        verify(dynamoDb, times(2)).batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class));
    }

    @Test
    void saveBatchShouldSplitLargeInputIntoChunksOfTwentyFive() {
        when(dynamoDb.batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class)))
                .thenReturn(BatchWriteItemResponse.builder().build());

        List<Report> reports = java.util.stream.IntStream.range(0, 26)
                .mapToObj(index -> report("loc-" + index, ReportType.RESERVATION))
                .toList();

        reportRepository.saveBatch(reports);

        ArgumentCaptor<BatchWriteItemRequest> requestCaptor = ArgumentCaptor.forClass(BatchWriteItemRequest.class);
        verify(dynamoDb, times(2)).batchWriteItem(requestCaptor.capture());
        List<BatchWriteItemRequest> requests = requestCaptor.getAllValues();
        assertEquals(25, requests.get(0).requestItems().get("test-Reports").size());
        assertEquals(1, requests.get(1).requestItems().get("test-Reports").size());
    }

    @Test
    void saveBatchShouldThrowWhenItemsRemainUnprocessedAfterRetries() {
        WriteRequest pendingWrite = WriteRequest.builder()
                .putRequest(PutRequest.builder().item(Map.of(
                        "locationId", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("loc-1").build(),
                        "timestamp", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("2026-03-19T13:30:00").build(),
                        "waiterId", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("waiter@example.com").build(),
                        "waiterName", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("Jane Doe").build(),
                        "reportType", software.amazon.awssdk.services.dynamodb.model.AttributeValue.builder().s("ORDER").build()
                )).build())
                .build();

        when(dynamoDb.batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class)))
                .thenReturn(BatchWriteItemResponse.builder()
                        .unprocessedItems(Map.of("test-Reports", List.of(pendingWrite)))
                        .build());

        assertThrows(IllegalStateException.class,
                () -> reportRepository.saveBatch(List.of(report("loc-1", ReportType.ORDER))));

        verify(dynamoDb, times(3)).batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class));
    }

    @Test
    void saveBatchShouldIgnoreEmptyInput() {
        reportRepository.saveBatch(List.of());

        verify(dynamoDb, never()).batchWriteItem(org.mockito.ArgumentMatchers.any(BatchWriteItemRequest.class));
    }

    private Report report(String locationId, ReportType reportType) {
        return new Report(
                locationId,
                LocalDateTime.of(2026, 3, 19, 13, 30),
                "waiter@example.com",
                "Jane Doe",
                reportType,
                reportType == ReportType.ORDER ? 42.5 : null,
                5,
                reportType == ReportType.RESERVATION ? 90 : null
        );
    }
}

