package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.FeedbackInformationMapper;
import com.restaurantbackendapp.mapper.FeedbackResponseMapper;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import javax.inject.Inject;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Repository for managing Feedback entities within the DynamoDB Feedback table.
 * <p>
 * This class handles all data access operations related to customer feedback and reviews,
 * utilizing the AWS Java SDK v2 and environment-specific table prefixes to safely route
 * queries to the correct database environment (e.g., "dev-Feedback", "test-Feedback").
 */
public class FeedbackRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    /**
     * Constructs a new FeedbackRepository.
     *
     * @param dynamoDB    The AWS DynamoDB client used to execute database requests.
     * @param tablePrefix The environment-specific prefix for the DynamoDB table, injected
     * dynamically based on the deployment configuration.
     */
    @Inject
    public FeedbackRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
    }

    /**
     * Retrieves a list of feedbacks for a specific restaurant location, filtered by feedback type.
     * <p>
     * This method executes an efficient query against the {@code locationId-index} Global Secondary
     * Index (GSI), using the location ID as the partition key. It safely filters the results using
     * expression attribute names to bypass DynamoDB's reserved keyword restriction on the word "type".
     * <p>
     * Crucially, this method utilizes the AWS SDK's {@code queryPaginator}. This ensures that if a
     * location has thousands of reviews exceeding DynamoDB's 1MB single-response limit, the SDK will
     * automatically manage the network calls to fetch all subsequent pages of data before returning.
     *
     * @param locationId The unique identifier of the restaurant location.
     * @param type       The specific category or type of feedback to filter by (e.g., "CUISINE_EXPERIENCE").
     * @return A {@link List} of {@link FeedbackByLocationResponse} objects containing the filtered feedback.
     * Returns an empty list if no matching feedbacks are found.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK encounters
     * a service or network error during the query operation.
     */
    public List<FeedbackByLocationResponse> getFeedbacksByLocationIdIndex(String locationId, String type) {
        Map<String, AttributeValue> expressionAttributeValues = Map.of(
                ":locId", AttributeValue.builder().s(locationId).build(),
                ":typeVal", AttributeValue.builder().s(type).build()
        );

        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-Feedback")
                .indexName("locationId-index")
                .keyConditionExpression("locationId = :locId")
                .filterExpression("#typ = :typeVal")
                .projectionExpression("feedbackId, rating, #comment, createdAt, isAnonymous, firstName, avatarUrl")
                .expressionAttributeNames(Map.of(
                        "#typ", "type",
                        "#comment", "comment" // 'comment' is occasionally a reserved word in some DB contexts; safer to alias
                ))
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        return dynamoDB.queryPaginator(queryRequest).items().stream()
                .map(FeedbackResponseMapper::fromDynamoItem)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves all feedback associated with a specific reservation.
     * <p>
     * This method utilizes the {@code reservationId-index} GSI to perform a targeted
     * query. It uses a ProjectionExpression to fetch only the fields required by
     * {@link FeedbackInformation}, ensuring efficient memory usage and network
     * throughput. Reserved words such as 'comment', 'rating', and 'type' are
     * handled via Expression Attribute Names.
     *
     * @param reservationId The unique identifier for the reservation.
     * @return A {@link List} of {@link FeedbackInformation} objects.
     */
    public List<FeedbackInformation> getFeedbacksByReservationId(String reservationId) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-Feedback")
                .indexName("reservationId-index")
                .keyConditionExpression("reservationId = :reservationId")
                .projectionExpression("feedbackId, #comm, createdAt, firstName, lastName, isAnonymous, isModerated, locationId, #rate, #typ")
                .expressionAttributeNames(Map.of(
                        "#comm", "comment",
                        "#rate", "rating",
                        "#typ", "type"
                ))
                .expressionAttributeValues(Map.of(
                        ":reservationId", AttributeValue.builder().s(reservationId).build()
                ))
                .build();

        QueryResponse queryResponse = dynamoDB.query(queryRequest);

        return queryResponse.items().stream()
                .map(FeedbackInformationMapper::feedbackFromAttributeValues)
                .toList();
    }
}
