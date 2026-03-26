package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.WaiterResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;
import java.util.stream.Collectors;

public class WaiterDetailedResponseMapper{
    public static WaiterResponse fromAttributeValue(Map<String, AttributeValue> item) {
        return new WaiterResponse(
                DynamoDbAttributeHelper.getStringOrEmpty(item, "userId"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "firstName"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "lastName"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "ratingCount"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "ratingSum"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "avatarUrl")

        );
    }

}
