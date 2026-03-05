package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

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
            final var queryParams = request.getQueryStringParameters();
            String locationId = queryParams.get("locationId");

            List<TableResponse> tables;
            if (locationId == null || locationId.isEmpty()) {
                tables = getAllTables();
            } else {
                try {
                    Integer guests = null;
                    if (queryParams.containsKey("guests")) {
                        guests = Integer.parseInt(queryParams.get("guests"));
                    }
                    tables = getTablesForLocation(locationId, guests);
                } catch (NumberFormatException e) {
                    return createSimpleResponse(400, Map.of("message", "Invalid number format for guests."), objectMapper, HEADERS);
                } catch (IllegalArgumentException e) {
                    return createSimpleResponse(400, Map.of("message", "Invalid ID format for locationId."), objectMapper, HEADERS);
                } catch (ItemNotFoundException e) {
                    return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HEADERS);
                }
            }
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

        List<TableResponse> tables = new ArrayList<>(scanResponse.items().size());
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

    /**
     * Retrieves available tables for a specific location, optionally filtered by guest capacity.
     * <p>
     * This method queries the Tables table using a global secondary index on locationId and capacity
     * to find all tables at the specified location. If a guest count is provided, only tables with
     * sufficient capacity are returned.
     * </p>
     *
     * @param locationId the ID of the location to query; must not be null or empty
     * @param guests the minimum number of guests the table should accommodate; if null, no capacity filter is applied
     * @return a list of TableResponse objects matching the criteria
     * @throws IllegalAccessException if locationId is null or empty
     * @throws ItemNotFoundException if no location exists with the given locationId
     */
    private List<TableResponse> getTablesForLocation(String locationId, Integer guests) throws IllegalAccessException, ItemNotFoundException {
        if (locationId == null || locationId.isEmpty())
            throw new IllegalAccessException("locationId must be not empty");

        var location = getLocationById(locationId);
        if (location == null) {
            throw new ItemNotFoundException(String.format("Location with ID %s not found.", locationId));
        }

        QueryRequest.Builder requestBuilder = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-Tables")
                .indexName("locationId-capacity-index");

        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locationId", DynamoDbMapper.str(locationId));
        String keyConditionExpression;
        if (guests != null) {
            keyConditionExpression = "locationId = :locationId AND capacity >= :guests";
            expressionValues.put("guests", DynamoDbMapper.num(guests.toString()));
        } else {
            keyConditionExpression = "locationId = :locationId";
        }

        QueryRequest request = requestBuilder
                .keyConditionExpression(keyConditionExpression)
                .expressionAttributeValues(expressionValues).build();

        QueryResponse response = dynamoDB.query(request);

        List<TableResponse> tables = new ArrayList<>(response.items().size());
        for (var item : response.items()) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
            Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

            tables.add(new TableResponse(
                    tableId,
                    locationId,
                    location.address(),
                    location.imageUrl(),
                    capacity,
                    List.of()
            ));
        }
        return tables;
    }

    /**
     * Gets a Location from Locations table by ID.
     *
     * @param locationId ID of the location to look for
     * @return LocationResponse if a Location was found, null otherwise
     */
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
