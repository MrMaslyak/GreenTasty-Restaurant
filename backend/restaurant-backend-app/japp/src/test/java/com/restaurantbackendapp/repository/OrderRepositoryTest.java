package com.restaurantbackendapp.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderRepository Tests")
class OrderRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    private OrderRepository orderRepository;

    private static final String TABLE_PREFIX = "test-prefix";
    private static final String TABLE_NAME = TABLE_PREFIX + "-Orders";

    @BeforeEach
    void setUp() {
        orderRepository = new OrderRepository(dynamoDB, TABLE_PREFIX);
    }

    @Test
    @DisplayName("Should return list of order totals when matching orders exist")
    void shouldReturnOrderTotalsSuccessfully() {
        List<Map<String, AttributeValue>> items = List.of(
                Map.of("totalPrice", AttributeValue.builder().n("45.50").build()),
                Map.of("totalPrice", AttributeValue.builder().n("12.00").build())
        );

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(items).build());

        List<Double> result = orderRepository.getOrderTotalsByReservationId("res-123");

        assertEquals(2, result.size());
        assertEquals(45.50, result.get(0));
        assertEquals(12.00, result.get(1));
    }

    @Test
    @DisplayName("Should return empty list when no orders are found for the reservation")
    void shouldReturnEmptyListWhenNoOrdersFound() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        List<Double> result = orderRepository.getOrderTotalsByReservationId("res-unknown");

        assertTrue(result.isEmpty());
    }
}
