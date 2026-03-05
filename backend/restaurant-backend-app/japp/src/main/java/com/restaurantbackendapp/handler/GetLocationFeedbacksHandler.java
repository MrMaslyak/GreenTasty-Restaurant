package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.PageFeedbackResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import javax.inject.Inject;
import java.util.*;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetLocationFeedbacksHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public GetLocationFeedbacksHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB
    ) {
        this.TABLE_PREFIX = tablePrefix;
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations/{id}/feedbacks";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String locationId = pathParams.get("id");

            //Validate the mandatory 'type' query parameter
            Map<String, String> queryParams = request.getQueryStringParameters();
            String type = (queryParams != null) ? queryParams.get("type") : null;

            if (type == null || (!type.equals("CUISINE_EXPERIENCE") && !type.equals("SERVICE_QUALITY"))) {
                return createSimpleResponse(400, Map.of("message", "Missing or invalid 'type' query parameter. Must be CUISINE_EXPERIENCE or SERVICE_QUALITY"), objectMapper, HEADERS);
            }

            //Query DynamoDB
            Map<String, String> expressionAttributesNames = Map.of(
                    "#typ", "type" // 'type' is a reserved keyword in DynamoDB, so we use an alias #typ
            );

            Map<String, AttributeValue> expressionAttributeValues = Map.of(
                    ":locId", AttributeValue.builder().s(locationId).build(),
                    ":typeVal", AttributeValue.builder().s(type).build()
            );

            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(TABLE_PREFIX + "-Feedback")
                    .indexName("locationId-index") // Specify the Global Secondary Index (GSI)
                    .keyConditionExpression("locationId = :locId")
                    .filterExpression("#typ = :typeVal") // Filter by feedback type directly in the database
                    .expressionAttributeNames(expressionAttributesNames)
                    .expressionAttributeValues(expressionAttributeValues)
                    .build();

            QueryResponse queryResponse = dynamoDB.query(queryRequest);

            //Map the database results to the DTO
            List<FeedbackByLocationResponse> feedbacks = new ArrayList<>();
            for (var item : queryResponse.items()) {

                // Extract data using the actual column keys from the DynamoDB table
                String dbFeedbackId = DynamoDbAttributeHelper.getStringOrEmpty(item, "feedbackId");
                int dbRating = getRateSafely(item, "rating");
                String dbComment = DynamoDbAttributeHelper.getStringOrEmpty(item, "comment");
                String dbCreatedAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdAt");
                String dbType = DynamoDbAttributeHelper.getStringOrEmpty(item, "type");

                // Name logic: check the anonymity flag
                boolean isAnonymous = item.containsKey("isAnonymous") &&
                        item.get("isAnonymous").bool() != null &&
                        item.get("isAnonymous").bool();
                String userName = isAnonymous ? "Anonymous" : DynamoDbAttributeHelper.getStringOrEmpty(item, "customerId");

                // Create the DTO (JSON field names expected by frontend remain correct: id, rate, date)
                feedbacks.add(new FeedbackByLocationResponse(
                        dbFeedbackId,
                        dbRating,
                        dbComment,
                        userName,
                        "",
                        dbCreatedAt,
                        dbType
                ));
            }

            // 5. In-memory sorting (if the 'sort' parameter is provided)
            Map<String, List<String>> multiValueParams = request.getMultiValueQueryStringParameters();
            List<String> sortParams = (multiValueParams != null) ? multiValueParams.get("sort") : null;

            if (sortParams != null && !sortParams.isEmpty()) {
                sortFeedbacks(feedbacks, sortParams);
            }

            // 6. Form the final response wrapped in PageFeedbackResponse
            PageFeedbackResponse responseBody = new PageFeedbackResponse(feedbacks);
            return createSimpleResponse(200, responseBody, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    // Safely extract the rating, mapping it to the provided key
    private int getRateSafely(Map<String, AttributeValue> item, String key) {
        Integer rate = DynamoDbAttributeHelper.getIntegerOrNull(item, key);
        return rate != null ? rate : 0; // Return 0 if the rating is missing
    }

    /**
     * Sorts the list of feedbacks in-place based on the provided sorting rules.
     * Supports multi-level sorting (e.g., sorting by rate, then by date).
     *
     * @param feedbacks  The list of FeedbackByLocationResponse objects to be sorted.
     * @param sortParams A list of sorting rules in the format "property,direction".
     * Supported properties: "date", "rate".
     * Supported directions: "asc" (default), "desc".
     * Example: ["rate,desc", "date,asc"]
     */
    private void sortFeedbacks(List<FeedbackByLocationResponse> feedbacks, List<String> sortParams) {
        Comparator<FeedbackByLocationResponse> combinedComparator = null;

        for (String sortRule : sortParams) {
            String[] parts = sortRule.split(",");
            String field = parts[0].trim();
            boolean isDesc = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc");

            Comparator<FeedbackByLocationResponse> currentComparator = null;

            if ("date".equalsIgnoreCase(field)) {
                currentComparator = Comparator.comparing(FeedbackByLocationResponse::getDate);
            } else if ("rate".equalsIgnoreCase(field)) {
                currentComparator = Comparator.comparingInt(FeedbackByLocationResponse::getRate);
            }

            if (currentComparator != null) {
                if (isDesc) {
                    currentComparator = currentComparator.reversed();
                }

                // Chain the comparators (for multi-level sorting)
                if (combinedComparator == null) {
                    combinedComparator = currentComparator;
                } else {
                    combinedComparator = combinedComparator.thenComparing(currentComparator);
                }
            }
        }

        if (combinedComparator != null) {
            feedbacks.sort(combinedComparator);
        }
    }
}