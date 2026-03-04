package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.Helper.ResponseHelper.createSimpleResponse;

public class GetLocationsHandler implements RouteHandler {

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
    public GetLocationsHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB
    ) {
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-Locations")
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            List<LocationResponse> locations = new ArrayList<>();
            for (var item : scanResponse.items()) {
                LocationResponse location = mapToLocationResponse(item);
                locations.add(location);
            }

            return createSimpleResponse(200, locations, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private static LocationResponse mapToLocationResponse(Map<String, AttributeValue> item) {
        String id = getItemOrEmptyString(item, "locationId");
        String address = getItemOrEmptyString(item, "address");
        String description = getItemOrEmptyString(item, "description");

        Integer totalCapacity = getItemOrNullInt(item, "totalCapacity");
        Double averageOccupancy = getItemOrNullDouble(item, "averageOccupancy");

        String imageUrl = getItemOrEmptyString(item, "imageUrl");

        Double rating = getItemOrNullDouble(item, "rating");

        return new LocationResponse(id, address, description, totalCapacity, averageOccupancy, imageUrl, rating);
    }

    /**
     * Gets a string value from the DynamoDB item map, or returns an empty string if the key is missing or the value is null.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return String value or empty string if key is missing/null
     */
    private static String getItemOrEmptyString(Map<String, AttributeValue> item, String key) {
        return item.containsKey(key) && item.get(key).s() != null ? item.get(key).s() : "";
    }

    /**
     * Gets an integer value from the DynamoDB item map, or returns null if the key is missing, the value is null,
     * or cannot be parsed as an integer.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return Integer value or null if key is missing or invalid
     */
    private static Integer getItemOrNullInt(Map<String, AttributeValue> item, String key) {
        if (item.containsKey(key) && item.get(key).n() != null) {
            try {
                return Integer.parseInt(item.get(key).n());
            } catch (NumberFormatException ignored) {
                // keep null
            }
        }
        return null;
    }

    /**
     * Gets a double value from the DynamoDB item map, or returns null if the key is missing, the value is null,
     * or cannot be parsed as a double.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return Double value or null if key is missing or invalid
     */
    private static Double getItemOrNullDouble(Map<String, AttributeValue> item, String key) {
        if (item.containsKey(key) && item.get(key).n() != null) {
            try {
                return Double.parseDouble(item.get(key).n());
            } catch (NumberFormatException ignored) {
                // keep null
            }
        }
        return null;
    }
}


