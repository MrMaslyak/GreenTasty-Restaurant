package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;

import javax.inject.Inject;
import java.util.Map;

public class StaffRepository {

    private final DynamoDbClient dynamoDB;
    private final String TABLE_NAME;

    @Inject
    public StaffRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_NAME = tablePrefix + "-StaffEmailList";
    }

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
}