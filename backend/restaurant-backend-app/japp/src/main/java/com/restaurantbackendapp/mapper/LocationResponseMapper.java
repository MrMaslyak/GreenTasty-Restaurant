package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class LocationResponseMapper {
    private LocationResponseMapper() {
    }

    public static LocationResponse fromAttributeValue(Map<String, AttributeValue> item) {
        String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String address = DynamoDbAttributeHelper.getStringOrEmpty(item, "address");
        String description = DynamoDbAttributeHelper.getStringOrEmpty(item, "description");

        Integer totalCapacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "totalCapacity");
        Double averageOccupancy = DynamoDbAttributeHelper.getDoubleOrNull(item, "averageOccupancy");

        String imageUrl = DynamoDbAttributeHelper.getStringOrEmpty(item, "imageUrl");

        Double ratingSum = DynamoDbAttributeHelper.getDoubleOrNull(item, "ratingSum");
        Integer ratingCount = DynamoDbAttributeHelper.getIntegerOrNull(item, "ratingCount");

        Double rating = -1.0;

        if (ratingSum != null && ratingCount != null && ratingCount > 0) {
            rating = ratingSum / ratingCount;
            rating = Math.round(rating * 10.0) / 10.0;
        }

        return new LocationResponse(id, address, description, totalCapacity, averageOccupancy, imageUrl, rating);
    }

}
