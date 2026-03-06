package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.request.ReservationRequest;
import com.restaurantbackendapp.model.response.ReservationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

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

            // 3. Save to DynamoDB
            String reservationId = UUID.randomUUID().toString();
            saveReservation(reservationId, customerId, req);

            // 4. Return response
            ReservationResponse response = new ReservationResponse(
                    reservationId,
                    customerId,
                    null,
                    req.tableNumber,
                    req.date,
                    req.timeFrom + "-" + req.timeTo,
                    req.guestsNumber != null ? Integer.parseInt(req.guestsNumber) : null,
                    "RESERVED"
            );
            return createSimpleResponse(200, response, objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500,
                    Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractCustomerId(APIGatewayProxyRequestEvent request) {
        Map<String, Object> authorizer = request.getRequestContext().getAuthorizer();
        if (authorizer.containsKey("claims")) {
            Map<String, String> claims = (Map<String, String>) authorizer.get("claims");
            String email = claims.get("email");
            return email != null ? email : claims.get("sub");
        }
        Object sub = authorizer.get("sub");
        return sub != null ? sub.toString() : null;
    }

    private void saveReservation(String reservationId, String customerId, ReservationRequest req) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", AttributeValue.builder().s(reservationId).build());
        item.put("customerId",    AttributeValue.builder().s(customerId).build());
        item.put("locationId",    AttributeValue.builder().s(req.locationId).build());
        item.put("tableId",       AttributeValue.builder().s(req.tableNumber).build());
        item.put("startTime",     AttributeValue.builder().s(req.date + "T" + req.timeFrom + ":00Z").build());
        item.put("endTime",       AttributeValue.builder().s(req.date + "T" + req.timeTo + ":00Z").build());
        item.put("status",        AttributeValue.builder().s("RESERVED").build());
        item.put("createdAt",     AttributeValue.builder().s(Instant.now().toString()).build());
        item.put("createdBy",     AttributeValue.builder().s("Customer").build());
        item.put("isAnonymous",   AttributeValue.builder().bool(false).build());

        if (req.guestsNumber != null) {
            item.put("guestsCount", AttributeValue.builder().n(req.guestsNumber).build());
        }

        dynamoDB.putItem(PutItemRequest.builder()
                .tableName(TABLE_PREFIX + "-Reservations")
                .item(item)
                .build());
    }
}