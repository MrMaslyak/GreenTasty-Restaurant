package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.FeedbackInformationMapper;
import com.restaurantbackendapp.mapper.FeedbackResponseMapper;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.util.S3Service;
import javax.inject.Inject;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FeedbackRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final S3Service s3Service;

    @Inject
    public FeedbackRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix, S3Service s3Service) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
        this.s3Service = s3Service;
    }

    /**
     * Extracted from GetLocationFeedbacksHandler.
     * Use this to fetch all feedbacks for a specific location and feedback type (e.g., CUISINE_EXPERIENCE).
     * It handles DynamoDB auto-pagination internally.
     */
    public List<FeedbackByLocationResponse> getFeedbacksByLocationIdIndex(String locationId, String type) {
        Map<String, String> expressionAttributesNames = Map.of("#typ", "type");
        Map<String, AttributeValue> expressionAttributeValues = Map.of(
                ":locId", AttributeValue.builder().s(locationId).build(),
                ":typeVal", AttributeValue.builder().s(type).build()
        );

        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-Feedback")
                .indexName("locationId-index")
                .keyConditionExpression("locationId = :locId")
                .filterExpression("#typ = :typeVal")
                .expressionAttributeNames(expressionAttributesNames)
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        List<FeedbackByLocationResponse> result = new ArrayList<>();

        for (var item : dynamoDB.queryPaginator(queryRequest).items()) {
            result.add(FeedbackResponseMapper.fromDynamoItem(item, s3Service));
        }

        return result;
    }

    /**
     * Extracted from GetReservationHandler.
     * Use this to retrieve all feedbacks associated with a specific reservation ID.
     */
    public List<FeedbackInformation> getFeedbacksByReservationId(String reservationId) {
        ScanRequest scanFeedbackRequest = ScanRequest.builder()
                .tableName(TABLE_PREFIX + "-Feedback")
                .filterExpression("reservationId = :reservationId")
                .expressionAttributeValues(Map.of(
                        ":reservationId", AttributeValue.builder().s(reservationId).build()
                ))
                .build();

        ScanResponse scanFeedbackResponse = dynamoDB.scan(scanFeedbackRequest);

        return scanFeedbackResponse.items().stream()
                .map(FeedbackInformationMapper::feedbackFromAttributeValues)
                .toList();
    }
}
