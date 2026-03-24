package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;
import java.util.stream.Collectors;

public class DishDetailedResponseMapper {

    public static DishDetailedResponse fromAttributeValue(Map<String, AttributeValue> item) {
        String vitamins = "";
        if (item.containsKey("vitaminsAndMinerals") && item.get("vitaminsAndMinerals").hasL()) {
            vitamins = item.get("vitaminsAndMinerals").l().stream()
                    .map(AttributeValue::s)
                    .collect(Collectors.joining(", "));
        }

        return new DishDetailedResponse(
                DynamoDbAttributeHelper.getStringOrEmpty(item, "dishId"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "name"),
                DynamoDbAttributeHelper.getDoubleOrNull(item, "price"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "weight"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "dishUrl"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "calories"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "carbohydrates"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "description"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "fats"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "protein"),
                vitamins
        );
    }
}