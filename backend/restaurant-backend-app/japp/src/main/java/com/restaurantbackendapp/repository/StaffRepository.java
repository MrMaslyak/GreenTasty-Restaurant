package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.WaiterDetailedResponseMapper;
import com.restaurantbackendapp.model.response.WaiterResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

import javax.inject.Inject;
import java.util.Map;
import java.util.Optional;

/**
 * Repository class responsible for interacting with DynamoDB to retrieve
 * staff and user-related information.
 */
public class StaffRepository {

    private final DynamoDbClient dynamoDB;
    private final String TABLE_NAME;
    private final String TABLE_USER_NAME;

    /**
     * Constructs a new StaffRepository.
     *
     * @param dynamoDB    the AWS SDK v2 client used to interact with DynamoDB
     * @param tablePrefix the environment-specific prefix used to resolve the actual DynamoDB table names
     */
    @Inject
    public StaffRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_NAME = tablePrefix + "-StaffEmailList";
        this.TABLE_USER_NAME =  tablePrefix + "-Users";
    }

    /**
     * Retrieves the location ID associated with a given staff member's email address.
     * Queries the StaffEmailList table to find the assigned restaurant location.
     *
     * @param email the email address of the staff member
     * @return the location ID as a String, or {@code null} if the email is not found in the database
     */
    public String getLocationIdByEmail(String email) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("email", AttributeValue.builder().s(email).build()))
                .build());

        if (!response.hasItem()) {
            return null;
        }

        return DynamoDbAttributeHelper.getStringOrEmpty(response.item(), "locationId");
    }

    /**
     * Retrieves detailed information about a waiter by their unique user ID.
     * Queries the Users table and maps the raw DynamoDB item to a WaiterResponse object.
     *
     * @param userId the unique identifier of the waiter
     * @return an {@link Optional} containing the {@link WaiterResponse} if the user is found,
     * or an empty {@link Optional} if no user exists with the provided ID
     */
    public Optional<WaiterResponse> getWaiterById(String userId) {
        System.out.println("[DEBUG Repo] Target Table Name: " + TABLE_USER_NAME);
        System.out.println("[DEBUG Repo] Searching with partition key 'userId' = " + userId);

        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_USER_NAME)
                .key(Map.of("userId", AttributeValue.builder().s(userId).build()))
                .build());

        if (!response.hasItem()) {
            System.out.println("[DEBUG Repo] DynamoDB query executed, but no item was found matching this key.");
            return Optional.empty();
        }

        System.out.println("[DEBUG Repo] Item found! Raw DynamoDB Item: " + response.item());
        return Optional.of(WaiterDetailedResponseMapper.fromAttributeValue(response.item()));
    }
}