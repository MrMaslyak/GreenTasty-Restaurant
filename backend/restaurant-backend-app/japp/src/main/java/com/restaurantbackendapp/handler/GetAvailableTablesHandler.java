package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.AvailabilitySchedular;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import static com.restaurantbackendapp.util.RestaurantConstants.START_OF_WORK;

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
        try {
            // Scan all tables
            ScanResponse scanResponse = dynamoDB.scan(
                    ScanRequest.builder()
                            .tableName(TABLE_PREFIX + "-Tables")
                            .build()
            );

            List<TableResponse> tables = new ArrayList<>();

            for (var item : scanResponse.items()) {
                String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
                String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
                Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

                // Get locationAddress, locationImgUrl  from Locations table
                String[] locationDetails = getLocationDetails(locationId);
                String locationAddress = locationDetails[0];
                String locationImgUrl = locationDetails[1];

                List<String> availableSlots = getAvailableTimeslots(tableId, null);

                tables.add(new TableResponse(
                        tableId,
                        locationId,
                        locationAddress,
                        locationImgUrl,
                        capacity,
                        availableSlots
                ));
            }

            return createSimpleResponse(200, tables, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    private String[] getLocationDetails(String locationId) {
        if (locationId == null || locationId.isEmpty()) return new String[]{"", ""};
        try {
            var result = dynamoDB.getItem(
                    GetItemRequest.builder()
                            .tableName(TABLE_PREFIX + "-Locations")
                            .key(Map.of("locationId",
                                    AttributeValue.builder().s(locationId).build()))
                            .build()
            );
            if (result.hasItem()) {
                String address = DynamoDbAttributeHelper.getStringOrEmpty(result.item(), "address");
                String imageUrl = DynamoDbAttributeHelper.getStringOrEmpty(result.item(), "imageUrl");
                return new String[]{address, imageUrl};
            }
        } catch (Exception ignored) {}
        return new String[]{"", ""};
    }

    private List<String> getAvailableTimeslots(String tableId, String date) {
        if (date == null || date.isEmpty()) {
            date = java.time.LocalDate.now().toString();
        }

        try {
            // 1. Query DynamoDB for reservations on this table for the given date
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(TABLE_PREFIX + "-Reservations")
                    .indexName("tableId-index") // Make sure this GSI exists in your AWS config!
                    .keyConditionExpression("tableId = :tid")
                    // Filter for the requested date AND ignore cancelled reservations
                    .filterExpression("begins_with(startTime, :date) AND #status <> :cancelled")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid", AttributeValue.builder().s(tableId).build(),
                            ":date", AttributeValue.builder().s(date).build(),
                            ":cancelled", AttributeValue.builder().s("Cancelled").build()
                    ))
                    .build();

            QueryResponse response = dynamoDB.query(queryRequest);

            // 2. Convert DynamoDB results into your Scheduler's Interval objects
            List<AvailabilitySchedular.Interval> takenSlots = new ArrayList<>();

            for (var item : response.items()) {
                String startIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime");
                String endIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime");

                takenSlots.add(new AvailabilitySchedular.Interval(
                        parseIsoToMinutes(startIso),
                        parseIsoToMinutes(endIso)
                ));
            }

            // 3. Sort chronologically (Crucial for the algorithm!)
            takenSlots.sort(null);

            // 4. Set the default requested time to 10:00 AM (600 minutes)
            int defaultRequestedTime = START_OF_WORK;

            // 5. Run the algorithm to get the fully snapped dynamic grid
            var availableIntervals = AvailabilitySchedular
                    .getDynamicAvailableSlots(defaultRequestedTime, takenSlots);

            // 6. Convert back to simple Strings for the JSON response
            List<String> formattedSlots = new ArrayList<>();
            for (var interval : availableIntervals) {
                formattedSlots.add(interval.toString());
            }

            return formattedSlots;

        } catch (Exception e) {
            System.err.println("Failed to fetch timeslots for table " + tableId + ": " + e.getMessage());
            return List.of();
        }
    }

    /**
     * Helper to extract exact minutes since midnight from an ISO string
     * e.g., "2026-03-05T14:30:00Z" -> 870
     */
    private int parseIsoToMinutes(String isoString) {
        int tIndex = isoString.indexOf('T');
        if (tIndex != -1 && isoString.length() >= tIndex + 6) {
            int hours = Integer.parseInt(isoString.substring(tIndex + 1, tIndex + 3));
            int mins = Integer.parseInt(isoString.substring(tIndex + 4, tIndex + 6));
            return hours * 60 + mins;
        }
        return 0; // Fallback if parsing fails
    }

}
