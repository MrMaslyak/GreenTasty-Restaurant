package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.UserRole;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDb;

    private UserRepository userRepository;

    private static final String TABLE_PREFIX = "test";
    private static final String TABLE_NAME   = TABLE_PREFIX + "-Users";

    @BeforeEach
    void setUp() {
        userRepository = new UserRepository(dynamoDb, TABLE_PREFIX);
    }

    // ─── findById ────────────────────────────────────────────────────────────────

    @Test
    void findByIdShouldReturnUserWhenItemExists() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(userItem("alice@example.com", "alice@example.com", "Alice", "Smith", UserRole.CUSTOMER.toString()))
                        .build());

        Optional<User> result = userRepository.findById("alice@example.com");

        assertTrue(result.isPresent());
        User user = result.get();
        assertEquals("alice@example.com", user.userId());
        assertEquals("alice@example.com", user.email());
        assertEquals(UserRole.CUSTOMER, user.userRole());
        assertEquals("Alice", user.firstName());
        assertEquals("Smith", user.lastName());
    }

    @Test
    void findByIdShouldReturnEmptyWhenItemNotFound() {
        when(dynamoDb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        Optional<User> result = userRepository.findById("nonexistent");

        assertTrue(result.isEmpty());
    }

    // ─── searchCustomers ──────────────────────────────────────────────────────────

    @Test
    void searchCustomersShouldReturnEmptyListWhenQueryIsNull() {
        List<User> result = userRepository.searchCustomers(null);

        assertTrue(result.isEmpty());
        verifyNoInteractions(dynamoDb);
    }

    @Test
    void searchCustomersShouldReturnEmptyListWhenQueryIsTooShort() {
        List<User> result = userRepository.searchCustomers("ab");

        assertTrue(result.isEmpty());
        verifyNoInteractions(dynamoDb);
    }

    @Test
    void searchCustomersShouldReturnEmptyListWhenQueryIsBlank() {
        List<User> result = userRepository.searchCustomers("  ");

        assertTrue(result.isEmpty());
        verifyNoInteractions(dynamoDb);
    }

    @Test
    void searchCustomersShouldReturnMatchingUsers() {
        when(dynamoDb.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .items(List.of(
                                userItem("alice@example.com", "alice@example.com", "Alice", "Smith", UserRole.CUSTOMER.toString())
                        ))
                        .build());

        List<User> result = userRepository.searchCustomers("alice");

        assertEquals(1, result.size());
        assertEquals("alice@example.com", result.get(0).email());
    }

    @Test
    void searchCustomersShouldReturnEmptyListWhenNoMatches() {
        when(dynamoDb.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        List<User> result = userRepository.searchCustomers("xyz");

        assertTrue(result.isEmpty());
    }

    @Test
    void searchCustomersShouldFilterByCustomerRoleInExpression() {
        when(dynamoDb.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        userRepository.searchCustomers("alice");

        ArgumentCaptor<ScanRequest> captor = ArgumentCaptor.forClass(ScanRequest.class);
        verify(dynamoDb).scan(captor.capture());

        ScanRequest request = captor.getValue();
        assertEquals(TABLE_NAME, request.tableName());
        assertTrue(request.filterExpression().contains("#userRole = :roleValue"));
        assertEquals(UserRole.CUSTOMER.toString(),
                request.expressionAttributeValues().get(":roleValue").s());
        assertEquals("role", request.expressionAttributeNames().get("#userRole"));
    }

    // ─── updateWaiterRatingAfterCreate ────────────────────────────────────────────

    @Test
    void updateWaiterRatingAfterCreateShouldIncrementCountByOne() {
        userRepository.updateWaiterRatingAfterCreate("waiter-1", 4);

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDb).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals(TABLE_NAME, request.tableName());
        assertEquals("waiter-1", request.key().get("userId").s());
        assertEquals("ADD ratingSum :scoreDelta, ratingCount :countDelta", request.updateExpression());
        assertEquals("4", request.expressionAttributeValues().get(":scoreDelta").n());
        assertEquals("1", request.expressionAttributeValues().get(":countDelta").n());
    }

    @Test
    void updateWaiterRatingAfterCreateShouldThrowWhenWaiterNotFound() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDb).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class,
                () -> userRepository.updateWaiterRatingAfterCreate("nonexistent-waiter", 4));
    }

    // ─── updateWaiterRatingAfterUpdate ────────────────────────────────────────────

    @Test
    void updateWaiterRatingAfterUpdateShouldUpdateWithDeltaWhenRatingChanged() {
        userRepository.updateWaiterRatingAfterUpdate("waiter-1", 3, 5);

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDb).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals("2", request.expressionAttributeValues().get(":scoreDelta").n());
        assertEquals("0", request.expressionAttributeValues().get(":countDelta").n());
    }

    @Test
    void updateWaiterRatingAfterUpdateShouldUseNegativeDeltaWhenRatingDecreased() {
        userRepository.updateWaiterRatingAfterUpdate("waiter-1", 5, 2);

        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDb).updateItem(captor.capture());

        UpdateItemRequest request = captor.getValue();
        assertEquals("-3", request.expressionAttributeValues().get(":scoreDelta").n());
        assertEquals("0", request.expressionAttributeValues().get(":countDelta").n());
    }

    @Test
    void updateWaiterRatingAfterUpdateShouldNotCallDynamoWhenRatingUnchanged() {
        userRepository.updateWaiterRatingAfterUpdate("waiter-1", 4, 4);

        verifyNoInteractions(dynamoDb);
    }

    @Test
    void updateWaiterRatingAfterUpdateShouldThrowWhenWaiterNotFound() {
        doThrow(ConditionalCheckFailedException.class)
                .when(dynamoDb).updateItem(any(UpdateItemRequest.class));

        assertThrows(ConditionalCheckFailedException.class,
                () -> userRepository.updateWaiterRatingAfterUpdate("nonexistent-waiter", 4, 3));
    }

    // ─── helpers ─────────────────────────────────────────────────────────────────

    private static Map<String, AttributeValue> userItem(
            String userId, String email,
            String firstName, String lastName, String role) {
        return Map.of(
                "userId",    AttributeValue.builder().s(userId).build(),
                "email",     AttributeValue.builder().s(email).build(),
                "firstName", AttributeValue.builder().s(firstName).build(),
                "lastName",  AttributeValue.builder().s(lastName).build(),
                "role",      AttributeValue.builder().s(role).build(),
                "avatarUrl", AttributeValue.builder().s("").build(),
                "createdAt", AttributeValue.builder().s("2026-01-01T00:00:00Z").build(),
                "updatedAt", AttributeValue.builder().s("2026-01-01T00:00:00Z").build()
        );
    }
}
