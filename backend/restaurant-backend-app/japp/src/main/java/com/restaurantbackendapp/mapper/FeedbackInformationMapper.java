package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class FeedbackInformationMapper {
    private FeedbackInformationMapper() {
    }

    public static FeedbackInformation fromAttributeValue(Map<String, AttributeValue> feedbackItem) {
        String feedbackId = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "feedbackId");
        String comment = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "comment");
        String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "createdAt");
        String firstName = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "firstName");
        String lastName = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "lastName");
        Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isAnonymous");
        Boolean isModerated = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isModerated");
        String locationId = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "locationId");
        Integer rating = DynamoDbAttributeHelper.getIntegerOrNull(feedbackItem, "rating");
        String typeStr = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "type");
        FeedbackType type = tryParseFeedbackType(typeStr);

        return new FeedbackInformation(
                feedbackId,
                comment,
                createdAt,
                firstName,
                isAnonymous,
                isModerated,
                lastName,
                locationId,
                rating,
                type
        );
    }

    private static FeedbackType tryParseFeedbackType(String type) {
        try {
            return FeedbackType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
