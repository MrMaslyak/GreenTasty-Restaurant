package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetAvailableTablesHandler implements RouteHandler {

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

    // Working hours: 10:00 - 22:00, slots every 90 minutes
    private static final int WORK_START_HOUR = 10;
    private static final int WORK_END_HOUR = 22;
    private static final int SLOT_DURATION_MIN = 90;

    @Inject
    public GetAvailableTablesHandler(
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
        return "/bookings/tables";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        //TODO implement params:
        //locationId str
        //date YYYY-mm-dd
        //time HH:MM
        //guests int

        //TODO:
        //1. If date and time not present, return all
        //2. If present, look at reservations table, return those that are not already booked
        try {
            // Scan all tables
            return createSimpleResponse(200, tables, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private List<TableResponse> getAllTables() {
        ScanResponse scanResponse = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-Tables")
                        .build()
        );

        List<TableResponse> tables = new ArrayList<>();
        // For response caching
        Map<String, LocationResponse> locations = new HashMap<>();

        for (var item : scanResponse.items()) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
            String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
            Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

            LocationResponse location;
            // Check cache first, fetch from DB if not present
            if (locations.containsKey(locationId)) {
                location = locations.get(locationId);
            } else {
                location = getLocationById(locationId);
            }

            String locationAddress = null;
            String locationImgUrl = null;
            if (location != null) {
                locationAddress = location.address();
                locationImgUrl = location.imageUrl();
                locations.put(locationId, location);
            }

            tables.add(new TableResponse(
                    tableId,
                    locationId,
                    locationAddress,
                    locationImgUrl,
                    capacity,
                    List.of()
            ));
        }

        return tables;
    }

    private LocationResponse getLocationById(String locationId) {
        var result = dynamoDB.getItem(
                GetItemRequest.builder()
                        .tableName(TABLE_PREFIX + "-Locations")
                        .key(Map.of("locationId",
                                AttributeValue.builder().s(locationId).build()))
                        .build()
        );
        if (result.hasItem()) {
            return LocationResponseMapper.fromAttributeValue(result.item());
        }
        return null;
    }

}
