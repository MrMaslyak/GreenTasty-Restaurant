package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageableObject;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;
import com.restaurantbackendapp.model.validator.FeedbacksListValidator;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.PaginationSortUtils;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import javax.inject.Inject;
import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import com.restaurantbackendapp.mapper.FeedbackResponseMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GetLocationFeedbacksHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final S3Service s3Service;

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
            DynamoDbClient dynamoDB,
            S3Service s3Service
    ) {
        this.TABLE_PREFIX = tablePrefix;
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        this.s3Service = s3Service;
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
            Map<String, String> queryParams = request.getQueryStringParameters();
            String type = (queryParams != null) ? queryParams.get("type") : null;

            if (!FeedbacksListValidator.isValidFeedbackType(type)) {
                return createSimpleResponse(400, Map.of("message", "Missing or invalid 'type' query parameter. Must be CUISINE_EXPERIENCE or SERVICE_QUALITY"), objectMapper, HEADERS);
            }
            int page = FeedbacksListValidator.parsePage(queryParams);
            int size = FeedbacksListValidator.parseSize(queryParams);

            List<FeedbackByLocationResponse> feedbacks = fetchFeedbacksFromDb(locationId, type);

            // Perform in-memory multi-criteria sorting (if 'sort' params are provided)
            Map<String, List<String>> multiValueParams = request.getMultiValueQueryStringParameters();
            List<String> sortParams = (multiValueParams != null) ? multiValueParams.get("sort") : null;
            PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

            //Slice the sorted array to extract only the requested page
            List<FeedbackByLocationResponse> pagedFeedbacks = PaginationSortUtils.getPage(feedbacks, page, size);

            //Calculate pagination metadata and wrap the result in a DTO
            int totalElements = feedbacks.size();
            int totalPages = (int) Math.ceil((double) totalElements / size);
            boolean isFirst = (page == 0);
            boolean isLast = (totalPages == 0 || page >= totalPages - 1);

            List<SortObject> sortObjects = PaginationSortUtils.parseSortObjects(sortParams);
            PageableObject pageable = new PageableObject(page, size, sortObjects);

            PageFeedbackListResponse responseBody = new PageFeedbackListResponse(
                    pagedFeedbacks, pageable, totalPages, totalElements, isFirst, isLast
            );

            return createSimpleResponse(200, responseBody, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    /**
     * Retrieves all feedbacks for a given location and type.
     * Uses the AWS SDK auto-paginator to seamlessly bypass DynamoDB's 1MB response limit,
     * ensuring all matching records are fetched without manual loop handling.
     */
    private List<FeedbackByLocationResponse> fetchFeedbacksFromDb(String locationId, String type) {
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
}