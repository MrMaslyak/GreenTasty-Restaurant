package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.HashMap;
import java.util.Map;

public class FeedbackMapper {
    private FeedbackMapper() {
    }

    public static Feedback fromAttributeValue(Map<String, AttributeValue> item) {
        String feedbackId = DynamoDbAttributeHelper.getStringOrEmpty(item, "feedbackId");
        String reservationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "reservationId");
        String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String avatarUrl = DynamoDbAttributeHelper.getStringOrEmpty(item, "avatarUrl");
        String typeRaw = DynamoDbAttributeHelper.getStringOrEmpty(item, "type");
        Integer rating = DynamoDbAttributeHelper.getIntegerOrNull(item, "rating");
        String comment = DynamoDbAttributeHelper.getStringOrEmpty(item, "comment");
        String firstName = DynamoDbAttributeHelper.getStringOrEmpty(item, "firstName");
        String lastName = DynamoDbAttributeHelper.getStringOrEmpty(item, "lastName");
        Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(item, "isAnonymous");
        Boolean isModerated = DynamoDbAttributeHelper.getBooleanOrNull(item, "isModerated");
        String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdAt");
        String updatedAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "updatedAt");

        return new Feedback(
                feedbackId,
                reservationId,
                locationId,
                avatarUrl,
                parseFeedbackType(typeRaw),
                rating,
                comment,
                firstName,
                lastName,
                isAnonymous,
                isModerated,
                createdAt,
                updatedAt
        );
    }

    public static Map<String, AttributeValue> toAttributeValue(Feedback feedback) {
        Map<String, AttributeValue> item = new HashMap<>();

        item.put("feedbackId", DynamoDbMapper.str(feedback.feedbackId()));
        item.put("reservationId", DynamoDbMapper.str(feedback.reservationId()));
        item.put("locationId", DynamoDbMapper.str(feedback.locationId()));
        item.put("avatarUrl", DynamoDbMapper.str(feedback.avatarUrl()));
        item.put("type", DynamoDbMapper.str(feedback.type().name()));
        item.put("rating", DynamoDbMapper.num(String.valueOf(feedback.rating())));
        item.put("comment", DynamoDbMapper.str(feedback.comment()));
        item.put("firstName", DynamoDbMapper.str(feedback.firstName()));
        item.put("lastName", DynamoDbMapper.str(feedback.lastName()));
        item.put("isAnonymous", DynamoDbMapper.bool(feedback.isAnonymous()));
        item.put("isModerated", DynamoDbMapper.bool(feedback.isModerated()));
        item.put("createdAt", DynamoDbMapper.str(feedback.createdAt()));
        item.put("updatedAt", DynamoDbMapper.str(feedback.updatedAt()));

        return item;
    }

    private static FeedbackType parseFeedbackType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return FeedbackType.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
