package com.restaurantbackendapp.handler.locations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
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

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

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
        String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String address = DynamoDbAttributeHelper.getStringOrEmpty(item, "address");
        String description = DynamoDbAttributeHelper.getStringOrEmpty(item, "description");

        Integer totalCapacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "totalCapacity");
        Double averageOccupancy = DynamoDbAttributeHelper.getDoubleOrNull(item, "averageOccupancy");

        String imageUrl = DynamoDbAttributeHelper.getStringOrEmpty(item, "imageUrl");

        Double rating = DynamoDbAttributeHelper.getDoubleOrNull(item, "rating");

        return new LocationResponse(id, address, description, totalCapacity, averageOccupancy, imageUrl, rating);
    }

}
