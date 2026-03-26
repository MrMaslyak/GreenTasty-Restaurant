package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.util.AvailabilityScheduler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.restaurantbackendapp.util.RestaurantConstants.TIME_TO_CLEAN_MIN;

/**
 * Repository for managing {@link Reservation} entities in AWS DynamoDB.
 * This class handles all data access operations related to reservations,
 * utilizing a prefixed table name for environment separation.
 */
public class ReservationRepository {

    private static final String TABLE_NAME = "Reservations";

    private final String tableFullName;
    private final DynamoDbClient dynamoDB;

    /**
     * Constructs a new ReservationRepository.
     *
     * @param tablePrefix The environment-specific prefix for the DynamoDB table (e.g., "dev", "prod").
     * @param dynamoDB    The AWS DynamoDB client used to execute requests.
     */
    @Inject
    public ReservationRepository(@TablePrefix String tablePrefix,
                                 DynamoDbClient dynamoDB) {
        this.tableFullName = tablePrefix + "-" + TABLE_NAME;
        this.dynamoDB = dynamoDB;
    }

    /**
     * Retrieves a reservation by its unique identifier.
     *
     * @param reservationId The UUID of the reservation to fetch.
     * @return An {@link Optional} containing the {@link Reservation} if found, or an empty Optional if it does not exist.
     * @throws DynamoDbException if the AWS SDK encounters a service or network error.
     */
    public Optional<Reservation> findById(String reservationId) {
        GetItemRequest request = GetItemRequest.builder()
                .tableName(tableFullName)
                .key(Map.of("reservationId",
                        AttributeValue.builder().s(reservationId).build()))
                .build();
        GetItemResponse response = dynamoDB.getItem(
                request
        );
        if (response.hasItem()) {
            return Optional.of(ReservationMapper.fromAttributeValue(response.item()));
        } else {
            return Optional.empty();
        }
    }

    /**
     * Updates the status of an existing reservation.
     * <p>
     * This method uses a condition expression to ensure that a new record is not implicitly
     * created (upserted) if the provided reservationId does not exist in the database.
     *
     * @param reservationId The UUID of the reservation to update.
     * @param status        The new status to apply. Must exactly match a defined {@link ReservationStatus} enum name.
     * @throws IllegalArgumentException        if the provided status string does not match any valid {@link ReservationStatus}.
     * @throws ConditionalCheckFailedException if the reservationId does not exist in the table.
     * @throws DynamoDbException               if the AWS SDK encounters a service or network error.
     */
    public void updateStatus(String reservationId, String status) {
        UpdateItemRequest updateItemRequest = UpdateItemRequest.builder()
                .tableName(tableFullName)
                .key(Map.of("reservationId", DynamoDbMapper.str(reservationId)))
                .updateExpression("SET #s = :status")
                .conditionExpression("attribute_exists(reservationId)")
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(":status", DynamoDbMapper.str(ReservationStatus.valueOf(status).name())))
                .build();

        dynamoDB.updateItem(updateItemRequest);
    }

    /**
     * Saves a new reservation to the database.
     * <p>
     * This method acts as a strict "Insert". It uses a condition expression to ensure
     * that it does not accidentally overwrite an existing reservation with the same ID.
     *
     * @param reservation The {@link Reservation} object to be saved.
     * @throws ConditionalCheckFailedException if a reservation with the exact same ID already exists.
     * @throws DynamoDbException               if the AWS SDK encounters a service or network error.
     */
    public void save(Reservation reservation) {
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(tableFullName)
                .item(ReservationMapper.toAttributeValue(reservation))
                .conditionExpression("attribute_not_exists(reservationId)")
                .build());
    }

    /**
     * Retrieves a list of reservations associated with a specific customer.
     * <p>
     * This method performs an efficient lookup by querying the "customerId-index"
     * Global Secondary Index (GSI) rather than scanning the entire table.
     * <p>
     * Note: This method currently retrieves up to the DynamoDB 1MB query size limit.
     *
     * @param customerId The unique identifier of the customer whose reservations are to be fetched.
     * @return A {@link List} of {@link Reservation} objects. Returns an empty list if no
     * reservations are found for the provided customerId.
     * @throws DynamoDbException if the AWS SDK encounters a service or network error.
     */
    public List<Reservation> findByCustomerId(String customerId) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("customerId-index")
                .keyConditionExpression("customerId = :customerId")
                .expressionAttributeValues(Map.of(":customerId", DynamoDbMapper.str(customerId)))
                .build();
        QueryResponse queryResponse = dynamoDB.query(queryRequest);

        return new ArrayList<>(queryResponse.items()
                .stream()
                .map(ReservationMapper::fromAttributeValue)
                .toList());
    }

    /**
     * Retrieves a list of all the reservations for a particular waiter
     *
     * @param waiterId waiterId (email) to look for
     * @return A list of reservations
     */
    public List<Reservation> findByWaiterId(String waiterId) {
        String filter = "#s <> :canceled";

        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("waiterId-startTime-index")
                .keyConditionExpression("waiterId = :waiterId")
                .filterExpression(filter)
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(
                        ":waiterId", DynamoDbMapper.str(waiterId),
                        ":canceled", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())
                ))
                .build();
        QueryResponse queryResponse = dynamoDB.query(queryRequest);

        return new ArrayList<>(queryResponse.items()
                .stream()
                .map(ReservationMapper::fromAttributeValue)
                .toList());
    }

    /**
     * Retrieves a list of reservations for a particular waiter that start after a particular date and time
     *
     * @param waiterId waiterId (email) to look for
     * @param datetime Reservation date and time to look for
     * @return A list of reservations
     */
    public List<Reservation> findByWaiterIdAndAfterDateTime(String waiterId, LocalDateTime datetime) {
        String filter = "#s <> :canceled";

        var dateTimeStr = datetime.toString();
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("waiterId-startTime-index")
                .keyConditionExpression("waiterId = :waiterId AND startTime >= :dateTime")
                .filterExpression(filter)
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(
                        ":waiterId", DynamoDbMapper.str(waiterId),
                        ":dateTime", DynamoDbMapper.str(dateTimeStr),
                        ":canceled", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())
                ))
                .build();

        var response = dynamoDB.query(queryRequest);
        return new ArrayList<>(response.items()
                .stream()
                .map(ReservationMapper::fromAttributeValue)
                .toList());
    }

    /**
     * Retrieves a list of reservations for a particular waiter that start on particular date at particular time
     *
     * @param waiterId waiterId (email) to look for
     * @param date     Reservation date to look for
     * @param time     Reservation time to look for
     * @return A list of reservations
     */
    public List<Reservation> findByWaiterIdAndDateTime(String waiterId, LocalDate date, LocalTime time) {
        String filter = "#s <> :canceled";

        var dateTimeStr = LocalDateTime.of(date, time).toString();
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("waiterId-startTime-index")
                .keyConditionExpression("waiterId = :waiterId AND startTime = :dateTime")
                .filterExpression(filter)
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(
                        ":waiterId", DynamoDbMapper.str(waiterId),
                        ":dateTime", DynamoDbMapper.str(dateTimeStr),
                        ":canceled", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())
                ))
                .build();

        var response = dynamoDB.query(queryRequest);
        return new ArrayList<>(response.items()
                .stream()
                .map(ReservationMapper::fromAttributeValue)
                .toList());
    }

    /**
     * Retrieves a list of reservations for a particular waiter that start on particular date
     *
     * @param waiterId waiterId (email) to look for
     * @param date     Reservation date to look for
     * @return A list of reservations
     */
    public List<Reservation> findByWaiterIdAndDate(String waiterId, LocalDate date) {
        String filter = "#s <> :canceled";

        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("waiterId-startTime-index")
                .keyConditionExpression("waiterId = :waiterId AND begins_with(startTime, :date)")
                .filterExpression(filter)
                .expressionAttributeNames(Map.of("#s", "status"))
                .expressionAttributeValues(Map.of(
                        ":waiterId", DynamoDbMapper.str(waiterId),
                        ":date", DynamoDbMapper.str(date.toString()),
                        ":canceled", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())
                ))
                .build();

        var response = dynamoDB.query(queryRequest);
        return new ArrayList<>(response.items()
                .stream()
                .map(ReservationMapper::fromAttributeValue)
                .toList());
    }

    /**
     * Updates the details of an existing reservation in the database.
     * <p>
     * This method modifies the start time, end time, and guest count of the specified reservation.
     * The provided local dates and times are concatenated and explicitly stored as UTC timestamps
     * (appending 'Z' to create an ISO-8601 format).
     * <p>
     * A condition expression is used to ensure that this operation acts as a strict update.
     * If no reservation exists with the given ID, the database will reject the request
     * rather than creating a new, incomplete record (preventing an accidental upsert).
     *
     * @param reservationId The unique identifier of the reservation to update.
     * @param date          The object containing the new date,
     *                      start time, end time, and guest count.
     * @throws ConditionalCheckFailedException if a reservation
     *                                         with the specified ID does not exist in the table.
     * @throws DynamoDbException               if the AWS SDK encounters a
     *                                         service or network error.
     */
    public void update(String reservationId, String date, String timeFrom, String timeTo, String guests) {
        dynamoDB.updateItem(UpdateItemRequest.builder()
                .tableName(tableFullName)
                .key(Map.of("reservationId", AttributeValue.builder().s(reservationId).build()))
                .updateExpression("SET startTime = :st, endTime = :et, guestsCount = :gc")
                .conditionExpression("attribute_exists(reservationId)")
                .expressionAttributeValues(Map.of(
                        ":st", DynamoDbMapper.str(date + "T" + timeFrom + ":00Z"),
                        ":et", DynamoDbMapper.str(date + "T" + timeTo + ":00Z"),
                        ":gc", DynamoDbMapper.num(guests)
                ))
                .build());
    }

    public void update(String reservationId, String date, String timeFrom, String timeTo, String guests,
                       String tableId, String locationId) {
        dynamoDB.updateItem(UpdateItemRequest.builder()
                .tableName(tableFullName)
                .key(Map.of("reservationId", AttributeValue.builder().s(reservationId).build()))
                .updateExpression("SET startTime = :st, endTime = :et, guestsCount = :gc, tableId = :tid, " +
                        "locationId = :lid")
                .conditionExpression("attribute_exists(reservationId)")
                .expressionAttributeValues(Map.of(
                        ":st", DynamoDbMapper.str(date + "T" + timeFrom + ":00Z"),
                        ":et", DynamoDbMapper.str(date + "T" + timeTo + ":00Z"),
                        ":gc", DynamoDbMapper.num(guests),
                        ":tid", DynamoDbMapper.str(tableId),
                        ":lid", DynamoDbMapper.str(locationId)
                ))
                .build());
    }

    /**
     * Retrieves all taken time slots for a specific table on a specific date.
     * <p>
     * This method utilizes the {@code getActiveReservations} helper to perform a
     * high-performance GSI query. The results are mapped to minute-based intervals
     * used by the {@link AvailabilityScheduler} to calculate remaining free time.
     *
     * @param tableId The unique identifier of the table.
     * @param date    The date to check in YYYY-MM-DD format.
     * @return A list of {@link AvailabilityScheduler.Interval} objects representing occupied slots.
     */
    public List<AvailabilityScheduler.Interval> findTakenSlots(String tableId, String date) {
        try {
            return getActiveReservations(tableId, date, null).stream()
                    .map(item -> new AvailabilityScheduler.Interval(
                            parseIsoToMinutes(DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime")),
                            parseIsoToMinutes(DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime"))
                    ))
                    .collect(Collectors.toCollection(ArrayList::new));
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /**
     * Checks if a new reservation request conflicts with existing active bookings.
     *
     * @param tableId  The ID of the table to check.
     * @param date     The reservation date.
     * @param timeFrom The requested start time (ISO or HH:mm).
     * @param timeTo   The requested end time (ISO or HH:mm).
     * @return {@code true} if an overlapping reservation exists, {@code false} otherwise.
     */
    public boolean hasConflictCreation(String tableId, String date, String timeFrom, String timeTo) {
        return hasConflict(null, tableId, date, timeFrom, timeTo, false);
    }

    /**
     * Checks if an updated reservation conflicts with others, excluding itself from the check.
     *
     * @param currentReservationId The ID of the reservation being updated.
     * @param tableId              The ID of the table.
     * @param date                 The reservation date.
     * @param timeFrom             The new start time.
     * @param timeTo               The new end time.
     * @return {@code true} if a conflict exists with a different reservation.
     */
    public boolean hasConflictUpdate(String currentReservationId, String tableId,
                                     String date, String timeFrom, String timeTo) {
        return hasConflict(currentReservationId, tableId, date, timeFrom, timeTo, true);
    }

    /**
     * Core logic for detecting time overlaps between reservations.
     * <p>
     * It queries active reservations via the {@code tableId-startTime-index} and evaluates
     * overlaps using the following condition: {@code (ReqStart < ExistEnd+Buffer) AND (ReqEnd > ExistStart)}.
     *
     * @param currentId   The ID to ignore (used during updates).
     * @param tableId     Target table ID.
     * @param date        Target date.
     * @param timeFrom    Requested start.
     * @param timeTo      Requested end.
     * @param excludeSelf Whether to filter out {@code currentId} from the results.
     * @return {@code true} if a collision is detected.
     */
    private boolean hasConflict(String currentId, String tableId, String date,
                                String timeFrom, String timeTo, boolean excludeSelf) {
        try {
            List<Map<String, AttributeValue>> reservations = getActiveReservations(tableId, date, excludeSelf ? currentId : null);

            if (reservations == null || reservations.isEmpty()) {
                return false;
            }

            LocalTime requestedFrom = LocalTime.parse(timeFrom);
            LocalTime requestedTo = LocalTime.parse(timeTo);

            for (var res : reservations) {
                OffsetDateTime existingStart = tryParseIsoDateTime(res.get("startTime").s());
                OffsetDateTime existingEnd = tryParseIsoDateTime(res.get("endTime").s());
                if (existingStart == null || existingEnd == null) {
                    continue;
                }

                LocalTime exFrom = existingStart.toLocalTime();
                LocalTime exTo = existingEnd.toLocalTime().plusMinutes(TIME_TO_CLEAN_MIN);

                if (requestedFrom.isBefore(exTo) && requestedTo.isAfter(exFrom)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // If there's an error querying, assume no conflict to allow the operation
        }

        return false;
    }

    /**
     * Executes a Query against the GSI to find all active (non-canceled) reservations.
     *
     * @param tableId   The partition key for the index.
     * @param date      The date prefix for the startTime sort key.
     * @param excludeId Optional ID to exclude from the results (used in updates).
     * @return A list of DynamoDB items matching the criteria.
     */
    private List<Map<String, AttributeValue>> getActiveReservations(String tableId, String date, String excludeId) {
        Map<String, String> names = Map.of("#s", "status");
        Map<String, AttributeValue> values = new HashMap<>();
        values.put(":tid", AttributeValue.builder().s(tableId).build());
        values.put(":date", AttributeValue.builder().s(date).build());
        values.put(":cancelled", AttributeValue.builder().s(ReservationStatus.CANCELED.toString()).build());

        String keyCondition = "tableId = :tid AND begins_with(startTime, :date)";
        String filter = "#s <> :cancelled";

        if (excludeId != null) {
            filter += " AND reservationId <> :selfId";
            values.put(":selfId", AttributeValue.builder().s(excludeId).build());
        }

        QueryRequest request = QueryRequest.builder()
                .tableName(tableFullName)
                .indexName("tableId-startTime-index")
                .keyConditionExpression(keyCondition)
                .filterExpression(filter)
                .expressionAttributeNames(names)
                .expressionAttributeValues(values)
                .projectionExpression("reservationId, startTime, endTime")
                .build();

        return dynamoDB.query(request).items();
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

    private static OffsetDateTime tryParseIsoDateTime(String isoDateTime) {
        try {
            return OffsetDateTime.parse(isoDateTime);
        } catch (Exception e) {
            return null;
        }
    }
}
