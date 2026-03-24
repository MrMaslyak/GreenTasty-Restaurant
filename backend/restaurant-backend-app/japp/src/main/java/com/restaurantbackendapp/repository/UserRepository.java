package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.UserMapper;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.UserRole;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class UserRepository {
    private final DynamoDbClient dynamoDb;
    private final String TABLE_NAME;

    @Inject
    public UserRepository(DynamoDbClient dynamoDb, @TablePrefix String tablePrefix) {
        this.dynamoDb = dynamoDb;
        this.TABLE_NAME = tablePrefix + "-Users";
    }

    public Optional<User> findById(String userId) {
        var request = GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("userId", DynamoDbMapper.str(userId)))
                .build();

        var response = dynamoDb.getItem(request);
        if (response.hasItem()) {
            return Optional.of(UserMapper.fromAttributeValue(response.item()));
        }
        return Optional.empty();
    }

    public List<User> searchCustomers(String searchQuery) {
        if (searchQuery == null || searchQuery.trim().length() < 3) {
            return new ArrayList<>();
        }

        String[] searchTerms = searchQuery.trim().toLowerCase().split("\\s+");

        List<String> filterConditions = new ArrayList<>();
        Map<String, AttributeValue> expressionAttributeValues = new HashMap<>();
        Map<String, String> expressionAttributeNames = new HashMap<>();

        expressionAttributeNames.put("#userRole", "role");
        expressionAttributeValues.put(":roleValue", AttributeValue.builder().s(UserRole.CUSTOMER.toString()).build());
        filterConditions.add("#userRole = :roleValue");

        for (int i = 0; i < searchTerms.length; i++) {
            String placeholder = ":val" + i;
            filterConditions.add("contains(searchString, " + placeholder + ")");
            expressionAttributeValues.put(placeholder, AttributeValue.builder().s(searchTerms[i]).build());
        }

        String filterExpression = String.join(" AND ", filterConditions);

        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(TABLE_NAME)
                .filterExpression(filterExpression)
                .expressionAttributeNames(expressionAttributeNames)
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        ScanResponse response = dynamoDb.scan(scanRequest);

        return response.items().stream()
                .map(UserMapper::fromAttributeValue)
                .collect(Collectors.toList());
    }

    /**
     * Atomically updates the running rating total and review count for a specific waiter.
     * <p>
     * This method uses DynamoDB's native {@code ADD} operation to safely increment or
     * decrement the {@code ratingSum} and {@code ratingCount} attributes without the risk
     * of race conditions during concurrent updates. If these attributes do not already
     * exist on the item, DynamoDB will automatically initialize them at 0 before adding.
     *
     * @param waiterId   The unique identifier of the waiter (mapped to the {@code userId} partition key).
     * @param scoreDelta The value to add to the total rating sum.
     * Use a positive value for new reviews (e.g., +5),
     * a negative value for deleted reviews (e.g., -4),
     * or the difference (newScore - oldScore) for updated reviews.
     * @param countDelta The value to add to the total rating count.
     * Use 1 for a new review, -1 for a deleted review, and 0 for an updated review.
     */
    public void updateWaiterRating(String waiterId, int scoreDelta, int countDelta) {

        String updateExpression = "ADD ratingSum :scoreDelta, ratingCount :countDelta";

        Map<String, AttributeValue> expressionAttributeValues = Map.of(
                ":scoreDelta", DynamoDbMapper.num(String.valueOf(scoreDelta)),
                ":countDelta", DynamoDbMapper.num(String.valueOf(countDelta))
        );

        UpdateItemRequest updateRequest = UpdateItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("userId", DynamoDbMapper.str(waiterId)))
                .updateExpression(updateExpression)
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        dynamoDb.updateItem(updateRequest);
    }
}