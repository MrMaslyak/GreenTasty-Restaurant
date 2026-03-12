package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class UpdateReservationHandler implements RouteHandler {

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
    public UpdateReservationHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB) {
        this.TABLE_PREFIX = tablePrefix;
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
    }

    @Override
    public String method() {
        return "PATCH";
    }

    @Override
    public String path() {
        return "/reservations/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams) {
        try {
            String reservationId = pathParams.get("id");
            if (reservationId == null || reservationId.isEmpty()) {
                return createSimpleResponse(400,
                        Map.of("message", "Reservation ID is required"), objectMapper, HEADERS);
            }

            String callerId = extractCallerId(request);
            if (callerId == null || callerId.isEmpty()) {
                return createSimpleResponse(401,
                        Map.of("message", "Unauthorized"), objectMapper, HEADERS);
            }

            Map<String, AttributeValue> existing = fetchReservation(reservationId);
            if (existing == null) {
                return createSimpleResponse(404,
                        Map.of("message", "Reservation not found"), objectMapper, HEADERS);
            }

            String customerId = DynamoDbAttributeHelper.getStringOrEmpty(existing, "customerId");
            String waiterId = DynamoDbAttributeHelper.getStringOrEmpty(existing, "waiterId");
            String status = DynamoDbAttributeHelper.getStringOrEmpty(existing, "status");
            

            if (!hasAccess(callerId, customerId, waiterId)) {
                return createSimpleResponse(403,
                        Map.of("message", "Access denied"), objectMapper, HEADERS);
            }

            if (!"Reserved".equals(status)) {
                return createSimpleResponse(400,
                        Map.of("message", "Only reservations with status 'Reserved' can be modified"),
                        objectMapper, HEADERS);
            }

            UpdateFields fields = resolveFields(request.getBody(), existing);
            

            if (!isValidDuration(fields.timeFrom(), fields.timeTo())) {
                return createSimpleResponse(400,
                        Map.of("message", "Reservation duration must be exactly 90 minutes"),
                        objectMapper, HEADERS);
            }

            if (isTooLateToModify(fields.date(), fields.timeFrom())) {
                return createSimpleResponse(400,
                        Map.of("message", "Modification is not allowed less than 30 minutes before reservation time"),
                        objectMapper, HEADERS);
            }

            String tableId = DynamoDbAttributeHelper.getStringOrEmpty(existing, "tableId");
            if (hasConflict(reservationId, tableId, fields.date(), fields.timeFrom(), fields.timeTo())) {
                return createSimpleResponse(409,
                        Map.of("message", "This table is already booked for the selected time"),
                        objectMapper, HEADERS);
            }

            RestaurantTable table = getTable(tableId);

            if (table == null) {
                return createSimpleResponse(404,
                        Map.of("message", "Table not found"), objectMapper, HEADERS);
            }

            Integer guestsNumber;
            try {
                guestsNumber = Integer.parseInt(fields.guests());

                if (guestsNumber < 1) {
                    return createSimpleResponse(400,
                            Map.of("message", "guests must be at least 1"), objectMapper, HEADERS);
                }
            } catch (NumberFormatException e) {
                return createSimpleResponse(400,
                        Map.of("message", "guests must be a valid number"), objectMapper, HEADERS);
            }
            if (table.capacity < Integer.parseInt(fields.guests())) {
                return createSimpleResponse(400,
                        Map.of("message", "Table capacity is not enough for the selected guests"),
                        objectMapper, HEADERS);
            }

            String locationAddress = getLocationAddress(table.locationId);

            persistUpdate(reservationId, fields);

            UpdateReservationResponse response = new UpdateReservationResponse(
                    reservationId, locationAddress, customerId, waiterId, tableId, table.tableNumber,
                    fields.date(), fields.timeFrom() + "-" + fields.timeTo(),
                    guestsNumber, status
            );
            return createSimpleResponse(200, response, objectMapper, HEADERS);

        }catch (NullPointerException e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Missing required fields."), objectMapper, HEADERS);
        }catch (IllegalArgumentException e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Illegal arguments."), objectMapper, HEADERS);
        }
        catch (UnrecognizedPropertyException e){
            String unknownField = e.getPropertyName();
            String userMessage = String.format(
                    "Unknown field \"%s\" in the query. Allowed fields: %s.",
                    unknownField,
                    String.join(", ", e.getKnownPropertyIds().stream().map(Object::toString).toList())
            );
            context.getLogger().log("ERROR: " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", userMessage), objectMapper, HEADERS);
        }catch (DateTimeParseException e){
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Invalid date or time format. Required: HH:MM."), objectMapper, HEADERS);
        }
        catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Bad request"), objectMapper, HEADERS);
        }
    }

    private String getLocationAddress(String locationId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Locations")
                .key(Map.of("locationId", AttributeValue.builder().s(locationId).build()))
                .build());

        Map<String, AttributeValue> item = response.item();
        if (item == null || item.isEmpty()) {
            return "";
        }
        return item.getOrDefault("address", AttributeValue.builder().s("").build()).s();
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private String extractCallerId(APIGatewayProxyRequestEvent request) {
        Map<String, Object> authorizer = request.getRequestContext().getAuthorizer();
        if (authorizer.containsKey("claims")) {
            return ((Map<String, String>) authorizer.get("claims")).get("email");
        }
        Object sub = authorizer.get("sub");
        return sub != null ? sub.toString() : null;
    }

    private Map<String, AttributeValue> fetchReservation(String reservationId) {
        var result = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Reservations")
                .key(Map.of("reservationId",
                        AttributeValue.builder().s(reservationId).build()))
                .build());
        return result.hasItem() ? result.item() : null;
    }

    private boolean hasAccess(String callerId, String customerId, String waiterId) {
        return callerId.equals(customerId) || callerId.equals(waiterId);
    }
    private boolean isValidDuration(String timeFrom, String timeTo) {
        int from = parseMinutes(timeFrom);
        int to = parseMinutes(timeTo);
        int duration = to - from;
        return duration == 90;
    }

    private UpdateFields resolveFields(String body, Map<String, AttributeValue> existing) throws Exception {
        String startTimeRaw = existing.containsKey("startTime")
                ? existing.get("startTime").s() : "";
        String endTimeRaw = existing.containsKey("endTime")
                ? existing.get("endTime").s() : "";

        String existingDate     = startTimeRaw.length() >= 10 ? startTimeRaw.substring(0, 10) : "";
        String existingTimeFrom = startTimeRaw.length() >= 16 ? startTimeRaw.substring(11, 16) : "";
        String existingTimeTo   = endTimeRaw.length()   >= 16 ? endTimeRaw.substring(11, 16)   : "";
        String existingGuests   = DynamoDbAttributeHelper.getStringOrEmpty(existing, "guestsCount");

        JsonNode node = objectMapper.readTree(body);
        return new UpdateFields(
                existingDate,
                node.has("timeFrom")     ? node.get("timeFrom").asText()     : existingTimeFrom,
                node.has("timeTo")       ? node.get("timeTo").asText()       : existingTimeTo,
                node.has("guestsNumber") ? node.get("guestsNumber").asText() : existingGuests
        );
    }

    private boolean isTooLateToModify(String date, String timeFrom) {
        LocalDateTime reservationStart = LocalDateTime.of(
                LocalDate.parse(date),
                LocalTime.parse(timeFrom, DateTimeFormatter.ofPattern("HH:mm"))
        );
        return LocalDateTime.now().isAfter(reservationStart.minusMinutes(30));
    }

    private void persistUpdate(String reservationId, UpdateFields fields) {
        Map<String, AttributeValueUpdate> updates = new HashMap<>();
        updates.put("startTime", AttributeValueUpdate.builder()
                .value(AttributeValue.builder()
                        .s(fields.date() + "T" + fields.timeFrom() + ":00Z").build())
                .action(AttributeAction.PUT).build());
        updates.put("endTime", AttributeValueUpdate.builder()
                .value(AttributeValue.builder()
                        .s(fields.date() + "T" + fields.timeTo() + ":00Z").build())
                .action(AttributeAction.PUT).build());
        updates.put("guestsCount", AttributeValueUpdate.builder()
                .value(AttributeValue.builder().n(fields.guests()).build())
                .action(AttributeAction.PUT).build());

        dynamoDB.updateItem(UpdateItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Reservations")
                .key(Map.of("reservationId",
                        AttributeValue.builder().s(reservationId).build()))
                .attributeUpdates(updates)
                .build());
    }

    private boolean hasConflict(String currentReservationId, String tableId,
                                String date, String timeFrom, String timeTo) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-Reservations")
                    .filterExpression("tableId = :tid" +
                            " AND begins_with(startTime, :date)" +
                            " AND reservationId <> :selfId" +
                            " AND #s <> :cancelled")
                    .expressionAttributeNames(Map.of("#s", "status"))
                    .expressionAttributeValues(Map.of(
                            ":tid",      AttributeValue.builder().s(tableId).build(),
                            ":date",     AttributeValue.builder().s(date).build(),
                            ":selfId",   AttributeValue.builder().s(currentReservationId).build(),
                            ":cancelled",AttributeValue.builder().s("Cancelled").build()
                    ))
                    .build();

            List<Map<String, AttributeValue>> reservations = dynamoDB.scan(scanRequest).items();
            int reqFrom = parseMinutes(timeFrom);
            int reqTo   = parseMinutes(timeTo);

            for (var res : reservations) {
                String st = DynamoDbAttributeHelper.getStringOrEmpty(res, "startTime");
                String et = DynamoDbAttributeHelper.getStringOrEmpty(res, "endTime");
                int existFrom = parseMinutes(st.length() >= 16 ? st.substring(11, 16) : "");
                int existTo   = parseMinutes(et.length() >= 16 ? et.substring(11, 16) : "") + 15;
                if (reqFrom < existTo && reqTo > existFrom) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private RestaurantTable getTable(String tableId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Tables")
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .build());
        if (response.hasItem()) {
            Map<String, AttributeValue> item = response.item();
            return new RestaurantTable(
                    DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId"),
                    DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId"),
                    DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity"),
                    DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber"),
                    DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId")
            );
        }
        return null;
    }


    private int parseMinutes(String time) {
        if (time == null || !time.contains(":")) return 0;
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    // ── inner record ───────────────────────────────────────────────────────────

    private record UpdateFields(String date, String timeFrom, String timeTo, String guests) {}
}