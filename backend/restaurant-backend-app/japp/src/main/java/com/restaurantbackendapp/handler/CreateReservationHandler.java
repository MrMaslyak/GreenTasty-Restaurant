package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.model.request.ReservationRequest;
import com.restaurantbackendapp.model.response.ReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.JWTUtil;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import javax.inject.Inject;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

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
            ReservationRequest req = objectMapper.readValue(request.getBody(), ReservationRequest.class);

            if (req.locationId == null || req.tableNumber == null ||
                    req.date == null || req.timeFrom == null || req.timeTo == null) {
                return createSimpleResponse(400,
                        Map.of("message", "Missing required fields"), objectMapper, HEADERS);
            }
            try {
                Integer.parseInt(req.tableNumber);
            } catch (NumberFormatException e) {
                return createSimpleResponse(400,
                        Map.of("message", "tableNumber must be a valid number"), objectMapper, HEADERS);
            }

            RestaurantTable table = getTable(req.locationId, req.tableNumber);

            // 3. Save to DynamoDB
            String reservationId = UUID.randomUUID().toString();
            saveReservation(reservationId, customerId, table.tableId, table.waiterId, req);

            // 4. Return response
            ReservationResponse response = new ReservationResponse(
                    reservationId,
                    customerId,
                    table.waiterId,
                    req.tableNumber,
                    req.date,
                    req.timeFrom + "-" + req.timeTo,
                    req.guestsNumber != null ? Integer.parseInt(req.guestsNumber) : null,
                    "RESERVED"
            );
            return createSimpleResponse(200, response, objectMapper, HEADERS);

        } catch (ItemNotFoundException e) {
            return createSimpleResponse(404,
                    Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401,
                    Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500,
                    Map.of("message", "Internal server error"), objectMapper, HEADERS);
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

        if (response.count() == 0) {
            throw new ItemNotFoundException("Table not found for locationId: " + locationId + " and tableNumber: " + tableNumber);
        }

        Map<String, AttributeValue> item = response.items().get(0);
        return new RestaurantTable(
                item.get("tableId").s(),
                item.get("locationId").s(),
                item.containsKey("capacity")   ? Integer.parseInt(item.get("capacity").n())   : null,
                item.containsKey("tableNumber") ? Integer.parseInt(item.get("tableNumber").n()) : null,
                item.containsKey("waiterId")    ? item.get("waiterId").s()                     : null
        );
    }

    private void saveReservation(String reservationId, String customerId, String tableId, String waiterId, ReservationRequest req) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", AttributeValue.builder().s(reservationId).build());
        item.put("customerId",    AttributeValue.builder().s(customerId).build());
        item.put("locationId",    AttributeValue.builder().s(req.locationId).build());
        item.put("tableId",       AttributeValue.builder().s(tableId).build());
        item.put("startTime",     AttributeValue.builder().s(req.date + "T" + req.timeFrom + ":00Z").build());
        item.put("endTime",       AttributeValue.builder().s(req.date + "T" + req.timeTo + ":00Z").build());
        item.put("status",        AttributeValue.builder().s("RESERVED").build());
        item.put("createdAt",     AttributeValue.builder().s(Instant.now().toString()).build());
        item.put("createdBy",     AttributeValue.builder().s("Customer").build());
        item.put("isAnonymous",   AttributeValue.builder().bool(false).build());
        if (waiterId != null) {
            item.put("waiterId", AttributeValue.builder().s(waiterId).build());
        }

        if (req.guestsNumber != null) {
            item.put("guestsCount", AttributeValue.builder().n(req.guestsNumber).build());
        }

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Reservations")
                .item(item)
                .build());
    }
}