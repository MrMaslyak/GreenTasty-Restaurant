package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;


import java.util.Map;

public class MenuItemsResponseMapper {

    public static MenuItemsResponse fromAttributeValue(Map<String, AttributeValue> item) {
        Boolean isOnStopDb = DynamoDbAttributeHelper.getBooleanOrNull(item, "isOnStop");
        boolean onStop = isOnStopDb != null ? isOnStopDb : false;

        Integer orderCountDb = DynamoDbAttributeHelper.getIntegerOrNull(item, "orderCount");
        int orderCount = orderCountDb != null ? orderCountDb : 0;

        return new MenuItemsResponse(
                DynamoDbAttributeHelper.getStringOrEmpty(item, "dishId"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "name"),
                DynamoDbAttributeHelper.getDoubleOrNull(item, "price"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "weight"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "dishUrl"),
                onStop,
                DynamoDbAttributeHelper.getIntegerOrNull(item, "calories"),
                orderCount
        );
    }
}