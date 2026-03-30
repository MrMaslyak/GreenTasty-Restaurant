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

    /**
     * Constructs a {@code UserRepository} with the given DynamoDB client and table prefix.
     *
     * @param dynamoDb    The DynamoDB client used to perform database operations.
     * @param tablePrefix The environment-specific prefix prepended to the table name
     *                    (e.g. {@code "dev"} resolves to {@code "dev-Users"}).
     */
    @Inject
    public UserRepository(DynamoDbClient dynamoDb, @TablePrefix String tablePrefix) {
        this.dynamoDb = dynamoDb;
        this.TABLE_NAME = tablePrefix + "-Users";
    }

    /**
     * Retrieves a user by their unique identifier.
     *
     * @param userId The unique identifier of the user to look up.
     * @return an {@link Optional} containing the {@link User} if found,
     *         or {@link Optional#empty()} if no user with the given ID exists.
     */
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

    /**
     * Searches for customers whose name or email matches the given query string.
     * <p>
     * The query is split on whitespace and each term must be present in the
     * stored {@code searchString} field (case-insensitive). Only users with the
     * {@link UserRole#CUSTOMER} role are returned.
     * <p>
     * Returns an empty list immediately — without querying DynamoDB — when the
     * query is {@code null}, blank, or shorter than 3 characters.
     *
     * @param searchQuery The search string entered by the caller (e.g. {@code "alice"} or {@code "alice smith"}).
     * @return A list of matching {@link User} objects, or an empty list if no matches are found
     *         or the query is too short.
     */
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
     * Updates the waiter's total rating sum and count after a new feedback entry is created.
     * <p>
     * This method increments the {@code ratingCount} by 1 and adds the {@code newRating}
     * to the {@code ratingSum}.
     *
     * @param waiterId The unique identifier for the waiter.
     * @param newRating  The rating value from the newly created feedback.
     */
    public void updateWaiterRatingAfterCreate(String waiterId, int newRating) {
        updateWaiterRating(waiterId, newRating, 1);
    }

    /**
     * Adjusts the waiter's total rating sum after an existing feedback entry is modified.
     * <p>
     * This method calculates the difference between the new and old rating and updates
     * the {@code ratingSum} accordingly. The {@code ratingCount} remains unchanged (delta is 0)
     * because no new review was added to the total.
     *
     * @param waiterId The unique identifier for the waiter.
     * @param oldRating  The rating value before the update.
     * @param newRating  The new rating value after the update.
     */
    public void updateWaiterRatingAfterUpdate(String waiterId, int oldRating, int newRating) {
        int deltaRating = newRating - oldRating;
        if (deltaRating != 0) {
            updateWaiterRating(waiterId, deltaRating, 0);
        }
    }

    /**
     * Atomically updates the running rating total and review count for a specific waiter.
     * <p>
     * Uses DynamoDB's {@code ADD} operation to ensure thread-safety and prevent race conditions
     * when multiple feedback entries are processed concurrently.
     * <p>
     * A {@code ConditionExpression} ({@code attribute_exists(userId)}) is applied to guard against
     * creating ghost items — if no user with the given {@code waiterId} exists in the table,
     * DynamoDB will throw a {@link ConditionalCheckFailedException}
     * instead of silently inserting a partial record.
     *
     * @param waiterId   The unique identifier of the waiter whose rating is being updated.
     * @param scoreDelta The value to add to the total rating sum (positive to increase, negative to decrease).
     * @param countDelta The value to add to the total review count (+1 for new feedback, -1 for deletion, 0 for update).
     * @throws ConditionalCheckFailedException if no user with the given {@code waiterId} exists in the table.
     */
    private void updateWaiterRating(String waiterId, int scoreDelta, int countDelta) {

        String updateExpression = "ADD ratingSum :scoreDelta, ratingCount :countDelta";

        Map<String, AttributeValue> expressionAttributeValues = Map.of(
                ":scoreDelta", DynamoDbMapper.num(String.valueOf(scoreDelta)),
                ":countDelta", DynamoDbMapper.num(String.valueOf(countDelta))
        );

        UpdateItemRequest updateRequest = UpdateItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("userId", DynamoDbMapper.str(waiterId)))
                .updateExpression(updateExpression)
                .conditionExpression("attribute_exists(userId)")
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        dynamoDb.updateItem(updateRequest);
    }
}