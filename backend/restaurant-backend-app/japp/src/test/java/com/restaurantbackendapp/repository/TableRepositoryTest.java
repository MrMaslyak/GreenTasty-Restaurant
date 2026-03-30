package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.RestaurantTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    private TableRepository tableRepository;

    @BeforeEach
    void setUp() {
        tableRepository = new TableRepository(dynamoDB, "table-prefix");
    }

    @Test
    void findByLocationAndNumberShouldReturnTableWhenFound() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(createTableItem("t-1", "loc-1", 4, 12, "w-1")))
                .build());

        Optional<RestaurantTable> result = tableRepository.findByLocationAndNumber("loc-1", "12");

        assertTrue(result.isPresent());
        assertEquals("t-1", result.get().tableId);
        assertEquals("loc-1", result.get().locationId);
        assertEquals(4, result.get().capacity);
        assertEquals(12, result.get().tableNumber);
        assertEquals("w-1", result.get().waiterId);
    }

    @Test
    void findByLocationAndNumberShouldReturnEmptyWhenNotFound() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of())
                .build());

        Optional<RestaurantTable> result = tableRepository.findByLocationAndNumber("loc-x", "99");

        assertTrue(result.isEmpty());
    }

    @Test
    void findByIdShouldReturnTableWhenItemExists() {
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(createTableItem("t-2", "loc-2", 6, 21, "w-2"))
                .build());

        Optional<RestaurantTable> result = tableRepository.findById("t-2");

        assertTrue(result.isPresent());
        assertEquals("t-2", result.get().tableId);
        assertEquals("loc-2", result.get().locationId);
        assertEquals(6, result.get().capacity);
        assertEquals(21, result.get().tableNumber);
        assertEquals("w-2", result.get().waiterId);
    }

    @Test
    void findByIdShouldReturnEmptyWhenItemMissing() {
        when(dynamoDB.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder().build());

        Optional<RestaurantTable> result = tableRepository.findById("missing");

        assertTrue(result.isEmpty());
    }

    @Test
    void findByCapacityShouldReturnTables() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(
                        createTableItem("t-1", "loc-1", 4, 11, "w-1"),
                        createTableItem("t-2", "loc-2", 8, 22, "w-2")
                ))
                .build());

        List<RestaurantTable> result = tableRepository.findByCapacity(4);

        assertEquals(2, result.size());
        assertEquals("t-1", result.get(0).tableId);
        assertEquals("t-2", result.get(1).tableId);
    }

    // ─── findByLocationIdAndCapacity ─────────────────────────────────────────────

    @Test
    void findByLocationIdAndCapacityShouldReturnAllLocationTablesWhenCapacityIsNull() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(
                        createTableItem("t-1", "loc-1", 2, 11, "w-1"),
                        createTableItem("t-2", "loc-1", 8, 12, "w-1")
                ))
                .build());

        List<RestaurantTable> result = tableRepository.findByLocationIdAndCapacity("loc-1", null);

        assertEquals(2, result.size());

        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(captor.capture());

        QueryRequest request = captor.getValue();
        assertEquals("locationId-capacity-index", request.indexName());
        assertEquals("locationId = :locId", request.keyConditionExpression());
        assertEquals("loc-1", request.expressionAttributeValues().get(":locId").s());
        assertTrue(!request.expressionAttributeValues().containsKey(":guests"));
    }

    @Test
    void findByLocationIdAndCapacityShouldAppendCapacityFilterWhenProvided() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(
                        createTableItem("t-2", "loc-1", 8, 12, "w-1")
                ))
                .build());

        List<RestaurantTable> result = tableRepository.findByLocationIdAndCapacity("loc-1", 4);

        assertEquals(1, result.size());
        assertEquals("t-2", result.get(0).tableId);
        assertEquals(8, result.get(0).capacity);

        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDB).query(captor.capture());

        QueryRequest request = captor.getValue();
        assertEquals("locationId-capacity-index", request.indexName());
        assertEquals("locationId = :locId AND #cap >= :guests", request.keyConditionExpression());
        assertEquals("loc-1", request.expressionAttributeValues().get(":locId").s());
        assertEquals("4", request.expressionAttributeValues().get(":guests").n());
    }

    @Test
    void findByLocationIdAndCapacityShouldReturnEmptyListWhenNoMatches() {
        when(dynamoDB.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of())
                .build());

        List<RestaurantTable> result = tableRepository.findByLocationIdAndCapacity("loc-unknown", 10);

        assertTrue(result.isEmpty());
    }

    private static Map<String, AttributeValue> createTableItem(
            String tableId,
            String locationId,
            int capacity,
            int tableNumber,
            String waiterId
    ) {
        return Map.of(
                "tableId", AttributeValue.builder().s(tableId).build(),
                "locationId", AttributeValue.builder().s(locationId).build(),
                "capacity", AttributeValue.builder().n(String.valueOf(capacity)).build(),
                "tableNumber", AttributeValue.builder().n(String.valueOf(tableNumber)).build(),
                "waiterId", AttributeValue.builder().s(waiterId).build()
        );
    }
}
