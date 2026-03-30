package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.response.WaiterResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDb;

    private StaffRepository staffRepository;

    private static final String TABLE_PREFIX = "test";
    private static final String TABLE_NAME_STAFF = TABLE_PREFIX + "-StaffEmailList";
    private static final String TABLE_NAME_USERS = TABLE_PREFIX + "-Users";

    @BeforeEach
    void setUp() {
        staffRepository = new StaffRepository(dynamoDb, TABLE_PREFIX);
    }

    // ─── getLocationIdByEmail ────────────────────────────────────────────────────

    @Test
    void getLocationIdByEmailShouldReturnLocationIdWhenItemExists() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(Map.of("locationId", AttributeValue.builder().s("loc-123").build()))
                        .build());

        String result = staffRepository.getLocationIdByEmail("waiter@restaurant.com");

        assertEquals("loc-123", result);

        // Verify correct table and keys were passed
        ArgumentCaptor<GetItemRequest> captor = ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDb).getItem(captor.capture());
        GetItemRequest request = captor.getValue();

        assertEquals(TABLE_NAME_STAFF, request.tableName());
        assertEquals("waiter@restaurant.com", request.key().get("email").s());
    }

    @Test
    void getLocationIdByEmailShouldReturnNullWhenItemNotFound() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build()); // hasItem() will be false

        String result = staffRepository.getLocationIdByEmail("unknown@restaurant.com");

        assertNull(result);
    }

    @Test
    void getLocationIdByEmailShouldReturnEmptyStringWhenLocationIdIsMissing() {
        // Simulates an item existing, but missing the "locationId" attribute
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(Map.of("email", AttributeValue.builder().s("waiter@restaurant.com").build()))
                        .build());

        String result = staffRepository.getLocationIdByEmail("waiter@restaurant.com");

        assertEquals("", result); // Expected behavior from DynamoDbAttributeHelper.getStringOrEmpty
    }

    // ─── getWaiterById ───────────────────────────────────────────────────────────

    @Test
    void getWaiterByIdShouldReturnWaiterWhenItemExists() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(waiterItem("waiter@restaurant.com", "waiter@restaurant.com", "John", "Doe"))
                        .build());

        Optional<WaiterResponse> result = staffRepository.getWaiterById("waiter@restaurant.com");

        assertTrue(result.isPresent());

        assertNotNull(result.get());

        ArgumentCaptor<GetItemRequest> captor = ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDb).getItem(captor.capture());
        GetItemRequest request = captor.getValue();

        assertEquals(TABLE_NAME_USERS, request.tableName());
        assertEquals("waiter@restaurant.com", request.key().get("userId").s());
    }

    @Test
    void getWaiterByIdShouldReturnEmptyWhenItemNotFound() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        Optional<WaiterResponse> result = staffRepository.getWaiterById("nonexistent-user");

        assertTrue(result.isEmpty());
    }

    // ─── helpers ─────────────────────────────────────────────────────────────────

    private static Map<String, AttributeValue> waiterItem(
            String userId, String email, String firstName, String lastName) {
        return Map.of(
                "userId",    AttributeValue.builder().s(userId).build(),
                "email",     AttributeValue.builder().s(email).build(),
                "firstName", AttributeValue.builder().s(firstName).build(),
                "lastName",  AttributeValue.builder().s(lastName).build(),
                "role",      AttributeValue.builder().s("WAITER").build(),
                "avatarUrl", AttributeValue.builder().s("").build(),
                "createdAt", AttributeValue.builder().s("2026-03-30T10:00:00Z").build(),
                "updatedAt", AttributeValue.builder().s("2026-03-30T10:00:00Z").build()
        );
    }
}
