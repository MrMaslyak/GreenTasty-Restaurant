package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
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

public class GetSpecialityDishesHandler implements RouteHandler {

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
    public GetSpecialityDishesHandler(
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
        return "/locations/{id}/speciality-dishes";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String locationId = pathParams.get("id");

            // Verify location exists
            if (!locationExists(locationId, context.getLogger())) {
                return createSimpleResponse(404, Map.of("message", "Location not found"), objectMapper, HEADERS);
            }

            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-MenuItems")
                    .filterExpression("locationId = :locationId")
                    .expressionAttributeValues(Map.of(
                            ":locationId", DynamoDbMapper.str(locationId)
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            List<DishResponse> dishes = new ArrayList<>();
            for (var item : scanResponse.items()) {
                DishResponse dish = mapToDishResponse(item);
                dishes.add(dish);
            }

            return createSimpleResponse(200, dishes, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    /**
     * Checks whether a Location with locationId exists or not and logs any errors.
     * @param locationId ID of the Location to search for
     * @param logger Logger instance to use
     * @return True if the Location exists, false if it does not or if an error occurred while searching for the Location in DB
     */
    private boolean locationExists(String locationId, LambdaLogger logger) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-Locations")
                    .filterExpression("locationId = :locationId")
                    .expressionAttributeValues(Map.of(
                            ":locationId", DynamoDbMapper.str(locationId)
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);
            return !scanResponse.items().isEmpty();
        } catch (Exception e) {
            logger.log("ERROR getting location: " + e.getClass().getName() + " - " + e.getMessage());
            return false;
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
