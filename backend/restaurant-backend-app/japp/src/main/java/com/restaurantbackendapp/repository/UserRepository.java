package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.UserMapper;
import com.restaurantbackendapp.model.User;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;

import javax.inject.Inject;
import java.util.Map;
import java.util.Optional;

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
}
