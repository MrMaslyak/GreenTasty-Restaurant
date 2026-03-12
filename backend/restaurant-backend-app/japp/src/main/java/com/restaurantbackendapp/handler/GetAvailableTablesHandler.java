package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.parser.TableAvailabilityQueryParser;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.AvailabilityScheduler;
import com.restaurantbackendapp.util.DateUtils;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import static com.restaurantbackendapp.util.RestaurantConstants.*;

public class GetAvailableTablesHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final String TABLES_TABLE_NAME;
    private final String LOCATIONS_TABLE_NAME;
    private final String RESERVATIONS_TABLE_NAME;
    private final S3Service s3Service;

    // Initial header setup for CORS
    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public GetAvailableTablesHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB,
            S3Service s3Service
    ) {
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
        this.TABLES_TABLE_NAME = TABLE_PREFIX + "-Tables";
        this.LOCATIONS_TABLE_NAME = TABLE_PREFIX + "-Locations";
        this.RESERVATIONS_TABLE_NAME = TABLE_PREFIX + "-Reservations";
        this.s3Service = s3Service;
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
            Map<String, String> queryParams = request.getQueryStringParameters();
            if (queryParams == null) {
                queryParams = Map.of();
            }

            TableAvailabilityQuery query;
            try {
                query = TableAvailabilityQueryParser.parse(queryParams, WORK_START_HOUR, WORK_END_HOUR);
            } catch (IllegalArgumentException e) {
                return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HEADERS);
            }

            if (query.date() != null && query.from() != null && DateUtils.isDateInPast(query.date(), query.from())) {
                return createSimpleResponse(400,
                        Map.of("message", "Date and time cannot be in the past."), objectMapper, HEADERS);
            }

            List<TableResponse> tables;

            if (query.locationId() != null && !query.locationId().isEmpty()) {
                tables = getTablesByLocationDateAndCapacity(
                        query.locationId(),
                        query.date(),
                        query.from(),
                        query.guests()
                );
            } else {
                tables = getAllTables(query.guests());
                tables = populateAvailableTimeslots(tables, query.date(), query.from());
            }

            tables.sort(Comparator.comparing(t -> t.tableId() != null ? t.tableId() : ""));
            return createSimpleResponse(200, Map.of("tables", tables), objectMapper, HEADERS);

        } catch (DateTimeException e) {
            return createSimpleResponse(400, Map.of("message", "Invalid datetime format " + e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Bad request"), objectMapper, HEADERS);
        }
    }

    private List<TableResponse> getTablesByLocationDateAndCapacity(
            String locationId, LocalDate date, LocalTime timeFrom, Integer guests) {

        LocationResponse location = getLocationById(locationId);
        if (location == null) {
            return Collections.emptyList();
        }

        try {
            Map<String, AttributeValue> expressionValues = new HashMap<>();
            expressionValues.put(":locId", AttributeValue.builder().s(locationId).build());

            String keyCondition = "locationId = :locId";
            Map<String, String> expressionNames = new HashMap<>();

            if (guests != null) {
                keyCondition += " AND #cap >= :guests";
                expressionValues.put(":guests", AttributeValue.builder().n(String.valueOf(guests)).build());
                expressionNames.put("#cap", "capacity");
            }

            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(TABLES_TABLE_NAME)
                    .indexName("locationId-capacity-index")
                    .keyConditionExpression(keyCondition)
                    .expressionAttributeValues(expressionValues)
                    .expressionAttributeNames(expressionNames.isEmpty() ? null : expressionNames)
                    .build();

            QueryResponse response = dynamoDB.query(queryRequest);

            List<TableResponse> tables = new ArrayList<>();
            String dateStr = date != null ? date.toString() : LocalDate.now().toString();

            for (var item : response.items()) {
                String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
                Integer tableNumber = DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber");
                Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

                List<String> availableSlots = getAvailableTimeslots(tableId, dateStr, timeFrom);

                if (!availableSlots.isEmpty()) {
                    tables.add(new TableResponse(
                            tableId,
                            tableNumber,
                            locationId,
                            location.address(),
                            location.imageUrl(),
                            capacity,
                            availableSlots
                    ));
                }
            }

            return tables;

        } catch (Exception e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    private List<TableResponse> getAllTables(Integer guests) {
        ScanResponse scanResponse = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(TABLES_TABLE_NAME)
                        .build()
        );

        List<TableResponse> tables = new ArrayList<>(scanResponse.items().size());
        Map<String, LocationResponse> locations = new HashMap<>();

        for (var item : scanResponse.items()) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
            String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
            Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");
            Integer number = DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber");

            if (guests != null && capacity != null && capacity < guests) {
                continue;
            }

            LocationResponse location;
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

            tables.add(new TableResponse(tableId, number, locationId, locationAddress, locationImgUrl, capacity, List.of()));
        }
        return tables;
    }

    private LocationResponse getLocationById(String locationId) {
        var result = dynamoDB.getItem(
                GetItemRequest.builder()
                        .tableName(LOCATIONS_TABLE_NAME)
                        .key(Map.of("locationId",
                                AttributeValue.builder().s(locationId).build()))
                        .build()
        );
        if (result.hasItem()) {
            return LocationResponseMapper.fromAttributeValue(result.item(), s3Service);
        }
        return null;
    }

    private List<TableResponse> populateAvailableTimeslots(List<TableResponse> tables, LocalDate date, LocalTime timeFrom) {
        String dateStr = (date != null) ? date.toString() : LocalDate.now().toString();

        List<TableResponse> tablesWithSlots = new ArrayList<>(tables.size());
        for (TableResponse table : tables) {
            List<String> availableSlots = getAvailableTimeslots(table.tableId(), dateStr, timeFrom);

            if (!availableSlots.isEmpty()) {
                tablesWithSlots.add(new TableResponse(
                        table.tableId(),
                        table.tableNumber(),
                        table.locationId(),
                        table.locationAddress(),
                        table.locationImgUrl(),
                        table.capacity(),
                        availableSlots
                ));
            }
        }
        return tablesWithSlots;
    }

    private List<String> getAvailableTimeslots(String tableId, String date, LocalTime timeFrom) {
        if (date == null || date.isEmpty()) {
            date = LocalDate.now().toString();
        }
        try {
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(RESERVATIONS_TABLE_NAME)
                    .indexName("tableId-index")
                    .keyConditionExpression("tableId = :tid")
                    .filterExpression("begins_with(startTime, :date) AND #status <> :cancelled")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid", AttributeValue.builder().s(tableId).build(),
                            ":date", AttributeValue.builder().s(date).build(),
                            ":cancelled", AttributeValue.builder().s("Cancelled").build()
                    ))
                    .build();

            QueryResponse response = dynamoDB.query(queryRequest);
            List<AvailabilityScheduler.Interval> takenSlots = new ArrayList<>();

            for (var item : response.items()) {
                String startIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime");
                String endIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime");
                takenSlots.add(new AvailabilityScheduler.Interval(parseIsoToMinutes(startIso), parseIsoToMinutes(endIso)));
            }

            takenSlots.sort(null);

            // Convert LocalTime to minutes since midnight for the scheduler
            int requestedTime = timeFrom != null
                    ? timeFrom.getHour() * 60 + timeFrom.getMinute()
                    : START_OF_WORK_MIN;

            System.out.println("DEBUG [getAvailableTimeslots]: calculated requestedTime (in minutes) = " + requestedTime);
            System.out.println("DEBUG [getAvailableTimeslots]: takenSlots passed to scheduler = " + takenSlots);

            // Fetching the intervals from the scheduler
            var availableIntervals = AvailabilityScheduler.getDynamicAvailableSlots(requestedTime, takenSlots);

            System.out.println("DEBUG [getAvailableTimeslots]: Raw intervals returned by scheduler = " + availableIntervals);

            List<String> formattedSlots = new ArrayList<>();
            for (var interval : availableIntervals) {
                formattedSlots.add(interval.toString());
            }

            System.out.println("DEBUG [getAvailableTimeslots]: Final formatted string slots = " + formattedSlots);

            return formattedSlots;

        } catch (Exception e) {
            System.err.println("Failed to fetch timeslots for table " + tableId + ": " + e.getMessage());
            e.printStackTrace();
            return List.of();
        }
    }

    private int parseIsoToMinutes(String isoString) {
        int tIndex = isoString.indexOf('T');
        if (tIndex != -1 && isoString.length() >= tIndex + 6) {
            int hours = Integer.parseInt(isoString.substring(tIndex + 1, tIndex + 3));
            int mins = Integer.parseInt(isoString.substring(tIndex + 4, tIndex + 6));
            return hours * 60 + mins;
        }
        return 0;
    }
}
