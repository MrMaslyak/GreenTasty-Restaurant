package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.ReportMapper;
import com.restaurantbackendapp.model.Report;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReportRepository {

    private static final String TABLE_NAME = "Reports";
    /**
     * AWS-imposed limitations.
     * <a href="https://docs.aws.amazon.com/amazondynamodb/latest/APIReference/API_BatchWriteItem.html">Details</a>
     */
    private static final int MAX_BATCH_WRITE_SIZE = 25;
    private static final int MAX_BATCH_RETRY_ATTEMPTS = 3;

    private final DynamoDbClient dynamoDb;
    private final String tableFullName;

    @Inject
    public ReportRepository(DynamoDbClient dynamoDb, @TablePrefix String tablePrefix) {
        this.dynamoDb = dynamoDb;
        this.tableFullName = tablePrefix + "-" + TABLE_NAME;
    }

    public void save(Report report) {
        dynamoDb.putItem(PutItemRequest.builder()
                .tableName(tableFullName)
                .item(ReportMapper.toAttributeValue(report))
                .build());
    }

    public void saveBatch(List<Report> reports) {
        if (reports == null || reports.isEmpty()) {
            return;
        }

        List<WriteRequest> writeRequests = reports.stream()
                .map(report -> WriteRequest.builder()
                        .putRequest(PutRequest.builder()
                                .item(ReportMapper.toAttributeValue(report))
                                .build())
                        .build())
                .toList();

        for (int start = 0; start < writeRequests.size(); start += MAX_BATCH_WRITE_SIZE) {
            int end = Math.min(start + MAX_BATCH_WRITE_SIZE, writeRequests.size());
            List<WriteRequest> batchChunk = new ArrayList<>(writeRequests.subList(start, end));
            writeChunkWithRetries(batchChunk);
        }
    }

    private void writeChunkWithRetries(List<WriteRequest> batchChunk) {
        Map<String, List<WriteRequest>> pendingItems = new HashMap<>();
        pendingItems.put(tableFullName, batchChunk);

        for (int attempt = 0; attempt < MAX_BATCH_RETRY_ATTEMPTS; attempt++) {
            BatchWriteItemResponse response = dynamoDb.batchWriteItem(BatchWriteItemRequest.builder()
                    .requestItems(pendingItems)
                    .build());

            pendingItems = extractPendingItems(response);
            if (pendingItems.isEmpty()) {
                return;
            }
        }

        int failedItemsCount = pendingItems.values().stream().mapToInt(List::size).sum();
        throw new IllegalStateException("Failed to batch save " + failedItemsCount + " report items after retries");
    }

    private Map<String, List<WriteRequest>> extractPendingItems(BatchWriteItemResponse response) {
        if (response == null || response.unprocessedItems() == null || response.unprocessedItems().isEmpty()) {
            return Map.of();
        }

        Map<String, List<WriteRequest>> pendingItems = new HashMap<>();
        response.unprocessedItems().forEach((tableName, requests) -> {
            if (requests != null && !requests.isEmpty()) {
                pendingItems.put(tableName, new ArrayList<>(requests));
            }
        });
        return pendingItems;
    }
}
