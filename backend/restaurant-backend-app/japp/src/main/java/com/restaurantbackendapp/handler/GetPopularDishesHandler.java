package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetPopularDishesHandler implements RouteHandler {
    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    // Initial header setup for CORS
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public GetPopularDishesHandler(
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB,
            @TablePrefix String tablePrefix) {
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        TABLE_PREFIX = tablePrefix;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/dishes/popular";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            final int POPULARITY_THRESHOLD = 10;

            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-MenuItems")
                    .filterExpression("orderCount >= :threshold")
                    .expressionAttributeValues(Map.of(
                            ":threshold", AttributeValue.builder().n(String.valueOf(POPULARITY_THRESHOLD)).build()
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            // Map from orderCount for sort, then sort, then converter in DishResponse
            List<DishResponse> dishes = scanResponse.items().stream()
                    .sorted((a, b) -> {
                        Integer countA = DynamoDbAttributeHelper.getIntegerOrNull(a, "orderCount");
                        Integer countB = DynamoDbAttributeHelper.getIntegerOrNull(b, "orderCount");
                        int ca = countA != null ? countA : 0;
                        int cb = countB != null ? countB : 0;
                        return Integer.compare(cb, ca); // descending
                    })
                    .limit(5)
                    .map(GetPopularDishesHandler::mapToDishResponse)
                    .toList();

            return createSimpleResponse(200, dishes, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private static DishResponse mapToDishResponse(Map<String, AttributeValue> item) {
        String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "dishId");
        String name = DynamoDbAttributeHelper.getStringOrEmpty(item, "name");
        Double price = DynamoDbAttributeHelper.getDoubleOrNull(item, "price");
        Integer weight = DynamoDbAttributeHelper.getIntegerOrNull(item, "weight");
        String imageUrl = DynamoDbAttributeHelper.getStringOrEmpty(item, "imageUrl");

        return new DishResponse(id, name, price, weight, imageUrl);
    }
}
