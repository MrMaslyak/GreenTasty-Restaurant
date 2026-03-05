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
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetAvailableTablesHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final String TABLES_TABLE_NAME;
    private final String LOCATIONS_TABLE_NAME;
    private final String RESERVATIONS_TABLE_NAME;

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
        this.TABLES_TABLE_NAME = TABLE_PREFIX + "-Tables";
        this.LOCATIONS_TABLE_NAME = TABLE_PREFIX + "-Locations";
        this.RESERVATIONS_TABLE_NAME = TABLE_PREFIX + "-Reservations";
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

            String locationId = queryParams.get("locationId");
            String dateParam = queryParams.get("date");
            String timeParam = queryParams.get("time");

            Integer guests = null;
            try {
                if (queryParams.containsKey("guests")) {
                    String guestsRaw = queryParams.get("guests");
                    if (guestsRaw == null || guestsRaw.isBlank()) {
                        return createSimpleResponse(400, Map.of("message", "Invalid number format for guests."), objectMapper, HEADERS);
                    }
                    guests = Integer.parseInt(guestsRaw);
                }
            } catch (NumberFormatException e) {
                return createSimpleResponse(400, Map.of("message", "Invalid number format for guests."), objectMapper, HEADERS);
            }

            boolean hasDate = dateParam != null && !dateParam.isBlank();
            boolean hasTime = timeParam != null && !timeParam.isBlank();
            LocalDate date = null;
            LocalTime timeFrom = null;
            LocalTime timeTo = null;
            if (hasDate || hasTime) {
                if (!hasDate || !hasTime) {
                    return createSimpleResponse(400,
                            Map.of("message", "Both date and time are required for availability filtering."),
                            objectMapper, HEADERS);
                }
                try {
                    date = LocalDate.parse(dateParam, DateTimeFormatter.ISO_LOCAL_DATE);
                    timeFrom = LocalTime.parse(timeParam, DateTimeFormatter.ofPattern("HH:mm"));
                    timeTo = timeFrom.plusMinutes(SLOT_DURATION_MIN);
                    if (timeTo.isBefore(timeFrom)) {
                        return createSimpleResponse(400,
                                Map.of("message", "Time must be within a single day."),
                                objectMapper, HEADERS);
                    }
                } catch (DateTimeException e) {
                    return createSimpleResponse(400,
                            Map.of("message", "Invalid date or time format. Use date=YYYY-MM-DD and time=HH:mm."),
                            objectMapper, HEADERS);
                }
            }

            List<TableResponse> tables;
            if (locationId == null || locationId.isEmpty()) {
                tables = getAllTables(guests);
            } else {
                try {
                    tables = getTablesForLocation(locationId, guests);
                } catch (IllegalArgumentException e) {
                    return createSimpleResponse(400, Map.of("message", "Invalid ID format for locationId."), objectMapper, HEADERS);
                } catch (ItemNotFoundException e) {
                    return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HEADERS);
                }
            }

            if (hasDate && hasTime) {
                tables = filterByAvailability(tables, date, timeFrom, timeTo);
            }

            return createSimpleResponse(200, tables, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    /**
     * Get all tables from DynamoDb that can seat a number of guests.
     *
     * @param guests The number of guests for the table
     * @return List of tables that have capacity equal to or greater than the number of guests
     */
    private List<TableResponse> getAllTables(Integer guests) {
        ScanResponse scanResponse = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(TABLES_TABLE_NAME)
                        .build()
        );

        List<TableResponse> tables = new ArrayList<>(scanResponse.items().size());
        // For response caching
        Map<String, LocationResponse> locations = new HashMap<>();

        for (var item : scanResponse.items()) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
            String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
            Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

            // Skip tables that do not meet capacity criteria
            if (guests != null && capacity != null && capacity < guests) {
                continue;
            }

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
     * @param guests     the minimum number of guests the table should accommodate; if null, no capacity filter is applied
     * @return a list of TableResponse objects matching the criteria
     * @throws IllegalArgumentException if locationId is null or empty
     * @throws ItemNotFoundException    if no location exists with the given locationId
     */
    private List<TableResponse> getTablesForLocation(String locationId, Integer guests) throws IllegalArgumentException, ItemNotFoundException {
        if (locationId == null || locationId.isEmpty())
            throw new IllegalArgumentException("locationId must be not empty");

        var location = getLocationById(locationId);
        if (location == null) {
            throw new ItemNotFoundException(String.format("Location with ID %s not found.", locationId));
        }

        QueryRequest.Builder requestBuilder = QueryRequest.builder()
                .tableName(TABLES_TABLE_NAME)
                .indexName("locationId-capacity-index");

        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locationId", DynamoDbMapper.str(locationId));
        String keyConditionExpression;
        if (guests != null) {
            keyConditionExpression = "locationId = :locationId AND capacity >= :guests";
            expressionValues.put(":guests", DynamoDbMapper.num(guests.toString()));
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
                        .tableName(LOCATIONS_TABLE_NAME)
                        .key(Map.of("locationId",
                                AttributeValue.builder().s(locationId).build()))
                        .build()
        );
        if (result.hasItem()) {
            return LocationResponseMapper.fromAttributeValue(result.item());
        }
        return null;
    }

    private List<TableResponse> filterByAvailability(List<TableResponse> tables,
                                                     LocalDate date,
                                                     LocalTime timeFrom,
                                                     LocalTime timeTo) {
        Set<String> bookedTableIds = getBookedTableIds(date, timeFrom, timeTo);
        if (bookedTableIds.isEmpty()) {
            return tables;
        }

        List<TableResponse> available = new ArrayList<>(tables.size());
        for (var table : tables) {
            if (!bookedTableIds.contains(table.tableId())) {
                available.add(table);
            }
        }
        return available;
    }

    private Set<String> getBookedTableIds(LocalDate date, LocalTime timeFrom, LocalTime timeTo) {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(RESERVATIONS_TABLE_NAME)
                .filterExpression("begins_with(startTime, :date) AND #s <> :cancelled")
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(
                        ":date", DynamoDbMapper.str(date.toString()),
                        ":cancelled", DynamoDbMapper.str("Cancelled")
                ))
                .build();

        List<Map<String, AttributeValue>> reservations = dynamoDB.scan(scanRequest).items();
        Set<String> bookedTableIds = new HashSet<>();

        LocalDateTime reqFrom = LocalDateTime.of(date, timeFrom);
        LocalDateTime reqTo = LocalDateTime.of(date, timeTo);

        for (var res : reservations) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(res, "tableId");
            if (tableId == null || tableId.isBlank()) {
                continue;
            }
            String startTime = DynamoDbAttributeHelper.getStringOrEmpty(res, "startTime");
            String endTime = DynamoDbAttributeHelper.getStringOrEmpty(res, "endTime");

            try {
                // Parse ISO datetime %Y-%m-%dT%H:%M:%SZ
                LocalDateTime existFrom = LocalDateTime.parse(startTime.substring(0, 19));
                LocalDateTime existTo = LocalDateTime.parse(endTime.substring(0, 19));

                // Check for overlap
                if (existFrom.isBefore(reqTo) && existTo.isAfter(reqFrom)) {
                    bookedTableIds.add(tableId);
                }
            } catch (Exception e) {
                // Skip malformed timestamps
            }
        }
        return bookedTableIds;
    }


}
