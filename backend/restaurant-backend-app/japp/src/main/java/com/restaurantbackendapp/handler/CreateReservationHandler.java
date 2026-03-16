package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.request.ReservationRequest;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DateUtils;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.JWTUtil;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;
import static com.restaurantbackendapp.util.RestaurantConstants.TIME_TO_CLEAN_MIN;

public class CreateReservationHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public CreateReservationHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB) {
        this.TABLE_PREFIX = tablePrefix;
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
    }

    @Override
    public String method() {
        return "POST";
    }

    @Override
    public String path() {
        return "/bookings/client";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            // 1. Extract customerId from JWT claims
            String customerId = extractCustomerId(request);
            if (customerId == null || customerId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HEADERS);
            }

            // 2. Parse request body
            //TODO: parse and validate query fields
            ReservationRequest req = objectMapper.readValue(request.getBody(), ReservationRequest.class);

            if (req.locationId == null || req.tableNumber == null ||
                    req.date == null || req.timeFrom == null || req.timeTo == null || req.guestsNumber == null) {
                return createSimpleResponse(400,
                        Map.of("message", "Missing required fields"), objectMapper, HEADERS);
            }
            try {
                Integer.parseInt(req.tableNumber);
            } catch (NumberFormatException e) {
                return createSimpleResponse(400,
                        Map.of("message", "tableNumber must be a valid number"), objectMapper, HEADERS);
            }

            // Валідація guestsNumber
            int parsedGuestsNumber;
            try {
                parsedGuestsNumber = Integer.parseInt(req.guestsNumber);
                if (parsedGuestsNumber <= 0) {
                    return createSimpleResponse(400,
                            Map.of("message", "guestsNumber must be greater than 0"), objectMapper, HEADERS);
                }
            } catch (NumberFormatException e) {
                return createSimpleResponse(400,
                        Map.of("message", "guestsNumber must be a valid positive number"), objectMapper, HEADERS);
            }

            if (!DateUtils.isValidDateTimeFormat(req.date, req.timeFrom, req.timeTo)) {
                return createSimpleResponse(400,
                        Map.of("message", "Invalid date or time format. Expected YYYY-MM-DD and HH:mm"), objectMapper, HEADERS);
            }

            if (DateUtils.isDateInPast(req.date, req.timeFrom)) {
                return createSimpleResponse(400,
                        Map.of("message", "Reservation time cannot be in the past"), objectMapper, HEADERS);
            }

            if (!DateUtils.isTimeRangeValid(req.timeFrom, req.timeTo)) {
                return createSimpleResponse(400,
                        Map.of("message", "Invalid time slot. Please select one of the available slots."), objectMapper, HEADERS);
            }

            RestaurantTable table = getTable(req.locationId, req.tableNumber);

            // Перевірка місткості стола
            if (table.capacity != null && parsedGuestsNumber > table.capacity) {
                return createSimpleResponse(400,
                        Map.of("message", String.format("Table %s capacity (%d) is not enough for %d guests",
                                req.tableNumber, table.capacity, parsedGuestsNumber)),
                        objectMapper, HEADERS);
            }

            // 3. Check for conflicts with existing reservations
            if (hasConflict(table.tableId, req.date, req.timeFrom, req.timeTo)) {
                return createSimpleResponse(409,
                        Map.of("message", "This table is already booked for the selected time"),
                        objectMapper, HEADERS);
            }

            // 4. Save to DynamoDB, if no conflicts found
            String reservationId = UUID.randomUUID().toString();
            Reservation reservation = new Reservation(
                    reservationId,
                    customerId,
                    table.waiterId,
                    table.tableId,
                    table.locationId,
                    parsedGuestsNumber,
                    req.date + "T" + req.timeFrom + ":00Z",
                    req.date + "T" + req.timeTo + ":00Z",
                    ReservationStatus.RESERVED,
                    false,
                    "Customer",
                    DynamoDbMapper.now()
            );
            saveReservation(reservation);

            // 5. Return response
            CreateReservationResponse response = new CreateReservationResponse(
                    reservationId,
                    customerId,
                    reservation.waiterId,
                    reservation.tableId,
                    req.date,
                    req.timeFrom + "-" + req.timeTo,
                    reservation.guestsCount,
                    reservation.status
            );
            return createSimpleResponse(200, response, objectMapper, HEADERS);

        }catch (UnrecognizedPropertyException e){
            String unknownField = e.getPropertyName();
            String userMessage = String.format(
                    "Unknown field \"%s\" in the query. Allowed fields: %s.",
                    unknownField,
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("ERROR: " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HEADERS);
        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404,
                    Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401,
                    Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            System.out.println(e.getClass().getName() + e.getMessage());
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Bad request"), objectMapper, HEADERS);
        }
    }

    private String extractCustomerId(APIGatewayProxyRequestEvent request) {
        String token = JWTUtil.extractToken(request);
        return JWTUtil.extractEmail(token, objectMapper);
    }

    private RestaurantTable getTable(String locationId, String tableNumber) throws ItemNotFoundException {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locationId", AttributeValue.builder().s(locationId).build());
        expressionValues.put(":tableNumber", AttributeValue.builder().n(tableNumber).build());

        QueryResponse response = dynamoDB.query(QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-Tables")
                .indexName("tableNumber-index")
                .keyConditionExpression("tableNumber = :tableNumber")
                .filterExpression("locationId = :locationId")
                .expressionAttributeValues(expressionValues)
                .build());

        List<Map<String, AttributeValue>> items = response.items();
        if (items == null || items.isEmpty()) {
            throw new ItemNotFoundException("Table not found for locationId: " + locationId + " and tableNumber: " + tableNumber);
        }

        Map<String, AttributeValue> item = items.get(0);
        return new RestaurantTable(
                item.get("tableId").s(),
                item.get("locationId").s(),
                item.containsKey("capacity") ? Integer.parseInt(item.get("capacity").n()) : null,
                item.containsKey("tableNumber") ? Integer.parseInt(item.get("tableNumber").n()) : null,
                item.containsKey("waiterId") ? item.get("waiterId").s() : null
        );
    }

    private void saveReservation(Reservation reservation) {
        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Reservations")
                .item(ReservationMapper.toAttributeValue(reservation))
                .build());
    }

    /**
     * Checks if the requested time slot conflicts with any existing reservations
     * for the same table on the same date.
     *
     * @param tableId  The table ID to check
     * @param date     The reservation date (YYYY-MM-DD)
     * @param timeFrom The start time (HH:mm)
     * @param timeTo   The end time (HH:mm)
     * @return true if there is a conflict, false otherwise
     */
    private boolean hasConflict(String tableId, String date, String timeFrom, String timeTo) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-Reservations")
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

    /**
     * Try to parse ISO datetime format.
     *
     * @param isoDateTime ISO datetime string to parse.
     * @return OffsetDateTime if successful, null if a parsing error was encountered.
     */
    private static OffsetDateTime tryParseIsoDateTime(String isoDateTime) {
        try {
            return OffsetDateTime.parse(isoDateTime);
        } catch (Exception e) {
            return null;
        }
    }
}
