package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.parser.TableAvailabilityQueryParser;
import com.restaurantbackendapp.model.query.TableAvailabilityQuery;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.TableResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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

            TableAvailabilityQuery query;
            try {
                query = TableAvailabilityQueryParser.parse(queryParams, WORK_START_HOUR, WORK_END_HOUR, SLOT_DURATION_MIN);
            } catch (IllegalArgumentException e) {
                return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HEADERS);
            }

            List<TableResponse> tables;
            if (query.locationId() == null || query.locationId().isEmpty()) {
                tables = getAllTables(query.guests());
            } else {
                try {
                    tables = getTablesForLocation(query.locationId(), query.guests());
                } catch (IllegalArgumentException e) {
                    return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HEADERS);
                } catch (ItemNotFoundException e) {
                    return createSimpleResponse(404, Map.of("message", e.getMessage()), objectMapper, HEADERS);
                }
            }

            if (query.date() != null || query.from() != null) {
                tables = filterByAvailability(tables, query.date(), query.from(), query.to());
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
        // If no date or time is provided, return all tables
        if (date == null && timeFrom == null && timeTo == null) {
            return tables;
        }

        Set<String> bookedTableIds;

        if (date != null && timeFrom == null) {
            // Filter for entire working day
            bookedTableIds = getBookedTableIds(date, LocalTime.of(WORK_START_HOUR, 0),
                    LocalTime.of(WORK_END_HOUR, 0));
        } else if (date == null && timeFrom != null) {
            // Filter for today and 1 month in advance
            bookedTableIds = getBookedTableIdsByTimeRange(timeFrom, timeTo);
        } else {
            // Filter for specific date and time
            bookedTableIds = getBookedTableIds(date, timeFrom, timeTo);
        }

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

    /**
     * Get booked table IDs for a specific date and timeslot.
     *
     * @param date     Date to check
     * @param timeFrom Start time of the slot
     * @param timeTo   End time of the slot
     * @return Set of table IDs that have reservations during this time on specified date
     */
    private Set<String> getBookedTableIds(LocalDate date, LocalTime timeFrom, LocalTime timeTo) {
        List<Map<String, AttributeValue>> reservations = scanReservations(date);
        return filterBookedTables(reservations, date, timeFrom, timeTo, false);
    }

    /**
     * Get booked table IDs for a specific time range across today and 1 month in advance.
     *
     * @param timeFrom Start time of the slot
     * @param timeTo   End time of the slot
     * @return Set of table IDs that have reservations during this time on any date
     */
    private Set<String> getBookedTableIdsByTimeRange(LocalTime timeFrom, LocalTime timeTo) {
        List<Map<String, AttributeValue>> reservations = scanReservations(null);
        return filterBookedTables(reservations, null, timeFrom, timeTo, true);
    }

    /**
     * Scans the reservations table, optionally filtering by date.
     *
     * @param date Optional date to filter reservations; if null, all non-cancelled reservations are returned
     * @return List of reservation items from DynamoDB
     */
    private List<Map<String, AttributeValue>> scanReservations(LocalDate date) {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        StringBuilder filterExpression = new StringBuilder();

        // Always filter out cancelled reservations
        filterExpression.append("#s <> :cancelled");
        expressionValues.put(":cancelled", DynamoDbMapper.str("Cancelled"));

        if (date != null) {
            filterExpression.append(" AND begins_with(startTime, :date)");
            expressionValues.put(":date", DynamoDbMapper.str(date.toString()));
        }

        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(RESERVATIONS_TABLE_NAME)
                .filterExpression(filterExpression.toString())
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(expressionValues)
                .build();

        return dynamoDB.scan(scanRequest).items();
    }

    /**
     * Filters reservations to find tables that are booked during the specified time range.
     *
     * @param reservations   List of reservation items from DynamoDB
     * @param date           Optional date for single-day queries; if null, checks across multiple dates
     * @param timeFrom       Start time of the requested slot
     * @param timeTo         End time of the requested slot
     * @param checkDateRange Whether to validate reservations are within today to one month in advance
     * @return Set of table IDs that have overlapping reservations
     */
    private Set<String> filterBookedTables(List<Map<String, AttributeValue>> reservations,
                                           LocalDate date,
                                           LocalTime timeFrom,
                                           LocalTime timeTo,
                                           boolean checkDateRange) {
        Set<String> bookedTableIds = new HashSet<>();
        LocalDate today = LocalDate.now();
        LocalDate oneMonthLater = today.plusMonths(1);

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

                // Check date range if needed (for time-only queries)
                if (checkDateRange) {
                    LocalDate reservationDate = existFrom.toLocalDate();
                    if (reservationDate.isBefore(today) || reservationDate.isAfter(oneMonthLater)) {
                        continue;
                    }
                }

                // Calculate requested time range
                LocalDate targetDate = date != null ? date : existFrom.toLocalDate();
                LocalDateTime reqFrom = LocalDateTime.of(targetDate, timeFrom);
                LocalDateTime reqTo = LocalDateTime.of(targetDate, timeTo);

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
