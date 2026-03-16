package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.ReservationMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.JWTUtil;
import jakarta.inject.Inject;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class CancelReservationHandler implements RouteHandler {

    private static final String TABLE_NAME = "Reservations";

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
    public CancelReservationHandler(ObjectMapper objectMapper,
                                    DynamoDbClient dynamoDB,
                                    @TablePrefix String tablePrefix) {
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
    }

    @Override
    public String method() {
        return "DELETE";
    }

    @Override
    public String path() {
        return "/reservations/{id}";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String callerEmail = JWTUtil.extractEmail(token, objectMapper);
            String reservationId = pathParams.get("id");

            //FIXME: why are we using scan and not GetItem if we are getting only 1 item?
            // Use GetItem instead
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-" + TABLE_NAME)
                    .filterExpression("reservationId = :reservationId")
                    .expressionAttributeValues(Map.of(
                            ":reservationId", DynamoDbMapper.str(reservationId)
                    ))
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            if (scanResponse.items().isEmpty()) {
                return createSimpleResponse(404, Map.of("message", "Reservation not found"), objectMapper, HEADERS);
            }

            Reservation reservation = null;
            for (var item : scanResponse.items()) {
                reservation = ReservationMapper.fromAttributeValue(item);
            }

            if (!callerEmail.equals(reservation.customerId) && !callerEmail.equals(reservation.waiterId)) {
                return createSimpleResponse(403, Map.of("message", "Access denied"), objectMapper, HEADERS);
            }
            if (reservation.status != ReservationStatus.RESERVED) {
                var errorMsg = String.format("Only reservations with status %s can be cancelled", ReservationStatus.RESERVED);
                return createSimpleResponse(400, Map.of("message", errorMsg), objectMapper, HEADERS);
            }
            LocalDateTime reservationStart = LocalDateTime.parse(reservation.startTime, DateTimeFormatter.ISO_DATE_TIME);
            if (LocalDateTime.now().isAfter(reservationStart.minusMinutes(30))) {
                return createSimpleResponse(400, Map.of("message", "Cancellation is not allowed less than 30 minutes before reservation time"), objectMapper, HEADERS);
            }

            context.getLogger().log("Cancellation requested by: " + callerEmail);

            Map<String, AttributeValue> key = Map.of(
                    "reservationId", DynamoDbMapper.str(reservation.reservationId)
            );

            UpdateItemRequest updateItemRequest = UpdateItemRequest.builder()
                    .tableName(TABLE_PREFIX + "-" + TABLE_NAME)
                    .key(key)
                    .updateExpression("SET #s = :status")
                    .expressionAttributeNames(Map.of("#s", "status"))
                    .expressionAttributeValues(Map.of(":status", DynamoDbMapper.str(ReservationStatus.CANCELED.toString())))
                    .build();

            dynamoDB.updateItem(updateItemRequest);

            Reservation updated = new Reservation(
                    reservation.reservationId,
                    reservation.customerId,
                    reservation.waiterId,
                    reservation.tableId,
                    reservation.locationId,
                    reservation.guestsCount,
                    reservation.startTime,
                    reservation.endTime,
                    ReservationStatus.CANCELED,
                    reservation.isAnonymous,
                    reservation.createdBy,
                    reservation.createdAt
            );

            return createSimpleResponse(200, updated, objectMapper, HEADERS);
        } catch (InvalidTokenException e) {
            return createSimpleResponse(401, Map.of("message", e.getMessage()), objectMapper, HEADERS);
        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Bad request"), objectMapper, HEADERS);
        }
    }
}
