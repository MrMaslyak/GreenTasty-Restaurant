package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class FeedbackResponseMapper {

    public static FeedbackByLocationResponse fromDynamoItem(Map<String, AttributeValue> item, S3Service s3Service) {
        String dbFeedbackId = DynamoDbAttributeHelper.getStringOrEmpty(item, "feedbackId");
        int dbRating = getRateSafely(item);
        String dbComment = DynamoDbAttributeHelper.getStringOrEmpty(item, "comment");
        String dbCreatedAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdAt");
        String dbType = DynamoDbAttributeHelper.getStringOrEmpty(item, "type");

        boolean isAnonymous = item.containsKey("isAnonymous") &&
                item.get("isAnonymous").bool() != null &&
                item.get("isAnonymous").bool();

        String userName = isAnonymous ? "Anonymous" : DynamoDbAttributeHelper.getStringOrEmpty(item, "firstName");
        String userAvatarUrl = isAnonymous ? "" :s3Service.generateSignedUrl(DynamoDbAttributeHelper.getStringOrEmpty(item, "avatarUrl"));
        return new FeedbackByLocationResponse(
                dbFeedbackId,
                dbRating,
                dbComment,
                userName,
                userAvatarUrl,
                dbCreatedAt,
                dbType
        );
    }

    private static int getRateSafely(Map<String, AttributeValue> item) {
        Integer rate = DynamoDbAttributeHelper.getIntegerOrNull(item, "rating");
        return rate != null ? rate : 0;
    }
}