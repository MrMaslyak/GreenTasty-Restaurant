package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.*;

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
     * @throws IllegalArgumentException if the provided status string does not match any valid {@link ReservationStatus}.
     * @throws ConditionalCheckFailedException if the reservationId does not exist in the table.
     * @throws DynamoDbException if the AWS SDK encounters a service or network error.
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
     * @throws DynamoDbException if the AWS SDK encounters a service or network error.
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

        List<Reservation> reservations = new ArrayList<>();

        for (Map<String, AttributeValue> item: queryResponse.items()) {
            reservations.add(ReservationMapper.fromAttributeValue(item));
        }

        return reservations;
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
     * @param date        The {@link UpdateReservationHandler.UpdateFields} object containing the new date,
     * start time, end time, and guest count.
     * @throws ConditionalCheckFailedException if a reservation
     * with the specified ID does not exist in the table.
     * @throws DynamoDbException if the AWS SDK encounters a
     * service or network error.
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

    /**
     * Retrieves all taken time slots for a specific table on a specific date.
     * <p>
     * Optimized to use a composite GSI (tableId-startTime-index). By moving the date check
     * from a FilterExpression to a KeyConditionExpression using 'begins_with',
     * DynamoDB only reads the relevant items for that specific day.
     *
     * @param tableId The unique identifier of the table.
     * @param date    The date to check (YYYY-MM-DD).
     * @return A list of {@link AvailabilityScheduler.Interval} objects representing occupied slots.
     */
    public List<AvailabilityScheduler.Interval> findTakenSlots(String tableId, String date) {
        try {
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(tableFullName)
                    .indexName("tableId-startTime-index")
                    .keyConditionExpression("tableId = :tid AND begins_with(startTime, :date)")
                    .filterExpression("#status <> :cancelled")
                    .projectionExpression("startTime, endTime")
                    .expressionAttributeNames(Map.of("#status", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid", AttributeValue.builder().s(tableId).build(),
                            ":date", AttributeValue.builder().s(date).build(),
                            ":cancelled", AttributeValue.builder().s(ReservationStatus.CANCELED.toString()).build()
                    ))
                    .build();

            QueryResponse response = dynamoDB.query(queryRequest);

            return response.items().stream()
                    .map(item -> new AvailabilityScheduler.Interval(
                            parseIsoToMinutes(DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime")),
                            parseIsoToMinutes(DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime"))
                    ))
                    .toList();

        } catch (Exception e) {
            return new ArrayList<>();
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

    public boolean hasConflictCreation(String tableId, String date, String timeFrom, String timeTo) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(tableFullName)
                    .filterExpression("tableId = :tid AND begins_with(startTime, :date) AND #s <> :cancelled")
                    .expressionAttributeNames(Map.of("#s", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid", DynamoDbMapper.str(tableId),
                            ":date", DynamoDbMapper.str(date),
                            ":cancelled", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())
                    ))
                    .build();

            List<Map<String, AttributeValue>> reservations = dynamoDB.scan(scanRequest).items();
            if (reservations == null || reservations.isEmpty()) {
                return false;
            }

            LocalDate requestedDate = LocalDate.parse(date);
            LocalTime requestedFrom = LocalTime.parse(timeFrom);
            LocalTime requestedTo = LocalTime.parse(timeTo);

            for (var res : reservations) {
                String itemTableId = DynamoDbAttributeHelper.getStringOrEmpty(res, "tableId");
                if (!tableId.equals(itemTableId)) {
                    continue;
                }

                String startTimeStr = DynamoDbAttributeHelper.getStringOrEmpty(res, "startTime");
                String endTimeStr = DynamoDbAttributeHelper.getStringOrEmpty(res, "endTime");
                OffsetDateTime existingStart = tryParseIsoDateTime(startTimeStr);
                OffsetDateTime existingEnd = tryParseIsoDateTime(endTimeStr);

                // Error in existing reservation datetime format
                if (existingStart == null || existingEnd == null) {
                    continue;
                }

                if (!requestedDate.equals(existingStart.toLocalDate())) {
                    continue;
                }

                LocalTime existingFrom = existingStart.toLocalTime();
                LocalTime existingToWithBuffer = existingEnd.toLocalTime().plusMinutes(TIME_TO_CLEAN_MIN);

                if (requestedFrom.isBefore(existingToWithBuffer) && requestedTo.isAfter(existingFrom)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // If there's an error querying, assume no conflict to allow the operation
            return false;
        }

        return false;
    }

    public boolean hasConflictUpdate(String currentReservationId, String tableId,
                                     String date, String timeFrom, String timeTo) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(tableFullName)
                    .filterExpression("tableId = :tid" +
                            " AND begins_with(startTime, :date)" +
                            " AND reservationId <> :selfId" +
                            " AND #s <> :cancelled")
                    .expressionAttributeNames(Map.of("#s", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid", AttributeValue.builder().s(tableId).build(),
                            ":date", AttributeValue.builder().s(date).build(),
                            ":selfId", AttributeValue.builder().s(currentReservationId).build(),
                            ":cancelled", AttributeValue.builder().s(ReservationStatus.CANCELED.toString()).build()
                    ))
                    .build();

            List<Map<String, AttributeValue>> reservations = dynamoDB.scan(scanRequest).items();
            int reqFrom = parseMinutes(timeFrom);
            int reqTo = parseMinutes(timeTo);

            for (var res : reservations) {
                String st = DynamoDbAttributeHelper.getStringOrEmpty(res, "startTime");
                String et = DynamoDbAttributeHelper.getStringOrEmpty(res, "endTime");
                int existFrom = parseMinutes(st.length() >= 16 ? st.substring(11, 16) : "");
                int existTo = parseMinutes(et.length() >= 16 ? et.substring(11, 16) : "") + 15;
                if (reqFrom < existTo && reqTo > existFrom) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }
    private int parseMinutes(String time) {
        if (time == null || !time.contains(":")) return 0;
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private static OffsetDateTime tryParseIsoDateTime(String isoDateTime) {
        try {
            return OffsetDateTime.parse(isoDateTime);
        } catch (Exception e) {
            return null;
        }
    }
}
