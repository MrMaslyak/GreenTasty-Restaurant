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
import com.restaurantbackendapp.util.AvailabilityScheduler;
import com.restaurantbackendapp.util.DateUtils;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
                query = TableAvailabilityQueryParser.parse(queryParams, WORK_START_HOUR, WORK_END_HOUR, TIME_TO_EAT_MIN);
            } catch (IllegalArgumentException e) {
                return createSimpleResponse(400, Map.of("message", e.getMessage()), objectMapper, HEADERS);
            }

            if (query.date() != null && query.from() != null && DateUtils.isDateInPast(query.date(), query.from())) {
                return createSimpleResponse(400,
                        Map.of("message", "Date and time cannot be in the past."), objectMapper, HEADERS);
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

            // Filter by availability based on date/time parameters
            if (query.date() != null || query.from() != null) {
                tables = filterByAvailability(tables, query.date(), query.from(), query.to());
            }

            // Populate available timeslots for each table
            tables = populateAvailableTimeslots(tables, query.date(), query.from());
            tables.sort(Comparator.comparing(t -> t.tableId() != null ? t.tableId() : ""));
            return createSimpleResponse(200, Map.of("tables", tables), objectMapper, HEADERS);

        } catch (DateTimeException e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Invalid datetime format " + e.getMessage()), objectMapper, HEADERS);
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
            Integer number = DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber");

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
                    number,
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
        Map<String, String> expressionNames = new HashMap<>();
        if (guests != null) {
            keyConditionExpression = "locationId = :locationId AND #cap >= :guests";
            expressionValues.put(":guests", DynamoDbMapper.num(guests.toString()));
            expressionNames.put("#cap", "capacity");
        } else {
            keyConditionExpression = "locationId = :locationId";
        }

        QueryRequest request = requestBuilder
                .keyConditionExpression(keyConditionExpression)
                .expressionAttributeValues(expressionValues)
                .expressionAttributeNames(expressionNames.isEmpty() ? null : expressionNames)
                .build();
        QueryResponse response = dynamoDB.query(request);

        List<TableResponse> tables = new ArrayList<>(response.items().size());
        for (var item : response.items()) {
            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
            Integer number = DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber");
            Integer capacity = DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity");

            tables.add(new TableResponse(
                    tableId,
                    number,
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
            return LocationResponseMapper.fromAttributeValue(result.item(), s3Service);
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

    /**
     * Populates available timeslots for each table in the list.
     *
     * @param tables List of tables to populate timeslots for
     * @param date   Optional date to generate slots for; if null, uses today
     * @return List of tables with populated availableSlots
     */
    private List<TableResponse> populateAvailableTimeslots(List<TableResponse> tables, LocalDate date, LocalTime timeFrom) {
        String dateStr = (date != null) ? date.toString() : LocalDate.now().toString();

        List<TableResponse> tablesWithSlots = new ArrayList<>(tables.size());
        for (TableResponse table : tables) {
            List<String> availableSlots = getAvailableTimeslots(table.tableId(), dateStr, timeFrom);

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

        return tablesWithSlots;
    }

    /**
     * Generates available timeslots for a specific table on a specific date using the dynamic scheduling algorithm.
     *
     * @param tableId Table ID to generate slots for
     * @param date    Date to generate slots for (ISO format: YYYY-MM-DD)
     * @return List of formatted timeslots (e.g., "10:00-11:30", "12:45-14:15")
     */
    private List<String> getAvailableTimeslots(String tableId, String date, LocalTime timeFrom) {
        if (date == null || date.isEmpty()) {
            date = LocalDate.now().toString();
        }

        try {
            // 1. Query DynamoDB for reservations on this table for the given date
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(RESERVATIONS_TABLE_NAME)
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

            // 2. Convert DynamoDB results into Scheduler's Interval objects
            List<AvailabilityScheduler.Interval> takenSlots = new ArrayList<>();

            for (var item : response.items()) {
                String startIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime");
                String endIso = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime");

                takenSlots.add(new AvailabilityScheduler.Interval(
                        parseIsoToMinutes(startIso),
                        parseIsoToMinutes(endIso)
                ));
            }

            // 3. Sort chronologically (Crucial for the algorithm!)
            takenSlots.sort(null);

            // 4. Set the requested time or default(10:00 AM)
            int requestedTime = timeFrom != null
                    ? timeFrom.getHour() * 60 + timeFrom.getMinute()
                    : START_OF_WORK_MIN;

            // 5. Run the algorithm to get the fully snapped dynamic grid
            var availableIntervals = AvailabilityScheduler
                    .getDynamicAvailableSlots(requestedTime, takenSlots);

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
