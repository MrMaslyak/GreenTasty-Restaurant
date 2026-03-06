package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class DishResponseMapper {
    private DishResponseMapper() {
    }

    public static DishResponse fromAttributeValue(Map<String, AttributeValue> item) {
        String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "dishId");
        String name = DynamoDbAttributeHelper.getStringOrEmpty(item, "name");
        Double price = DynamoDbAttributeHelper.getDoubleOrNull(item, "price");
        Integer weight = DynamoDbAttributeHelper.getIntegerOrNull(item, "weight");
        String imageUrl = S3Service.generateSignedUrl(DynamoDbAttributeHelper.getStringOrEmpty(item, "imageUrl"));

        return new DishResponse(id, name, price, weight, imageUrl);
    }
}
