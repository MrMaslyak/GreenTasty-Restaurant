package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import com.restaurantbackendapp.util.S3Service;

import java.util.Map;

public class LocationResponseMapper {
    private LocationResponseMapper() {
    }

    public static LocationResponse fromAttributeValue(Map<String, AttributeValue> item, S3Service s3Service) {
        String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String address = DynamoDbAttributeHelper.getStringOrEmpty(item, "address");
        String description = DynamoDbAttributeHelper.getStringOrEmpty(item, "description");

        Integer totalCapacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "totalCapacity");
        Double averageOccupancy = DynamoDbAttributeHelper.getDoubleOrNull(item, "averageOccupancy");

        String imageUrl = s3Service.generateSignedUrl(DynamoDbAttributeHelper.getStringOrEmpty(item, "imageUrl"));

        Double rating = DynamoDbAttributeHelper.getDoubleOrNull(item, "rating");

        return new LocationResponse(id, address, description, totalCapacity, averageOccupancy, imageUrl, rating);
    }

}
