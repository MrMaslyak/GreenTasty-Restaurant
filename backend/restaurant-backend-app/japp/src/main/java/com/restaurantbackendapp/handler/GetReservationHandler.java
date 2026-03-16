package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.exception.InvalidTokenException;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.ReservationStatus;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.OrderInformation;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.model.response.WaiterInformationResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.JWTUtil;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.sts.model.ExpiredTokenException;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetReservationHandler implements RouteHandler {

    private static final String TABLE_NAME_RESERVATIONS = "Reservations";
    private static final String TABLE_NAME_ORDERS = "Orders";
    private static final String TABLE_NAME_FEEDBACKS = "Feedback";
    private static final String TABLE_NAME_LOCATIONS = "Locations";
    private static final String TABLE_NAME_TABLES = "Tables";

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
    public GetReservationHandler(ObjectMapper objectMapper,
                                 DynamoDbClient dynamoDB,
                                 @TablePrefix String tablePrefix){
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/reservations";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            String token = JWTUtil.extractToken(request);
            String currentEmail = JWTUtil.extractEmail(token, objectMapper);

            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-" + TABLE_NAME_RESERVATIONS)
                    .filterExpression("customerId = :customerId")
                    .expressionAttributeValues(Map.of(
                            ":customerId", DynamoDbMapper.str((currentEmail))
                    ))
                    .build();
            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            List<ReservationDetailResponse> reservations = new ArrayList<>();

            for(var item : scanResponse.items()){
                String reservationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "reservationId");
                String statusStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "status");
                ReservationStatus status = ReservationStatus.valueOf(statusStr);
                String[] dateWithTime = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime").split("T");
                String date = dateWithTime[0];
                String startTime = dateWithTime[1];
                String[] endTimeWithDate = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime").split("T");
                String endTime = endTimeWithDate[1];
                String timeSlot = startTime + " - " + endTime;
                Integer guestsNumber = DynamoDbAttributeHelper.getIntegerOrNull(item, "guestsCount");
                String waiterId = DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId");
                String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");

                ScanRequest scanOrderRequest = ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-" + TABLE_NAME_ORDERS)
                        .filterExpression("reservationId = :reservationId")
                        .expressionAttributeValues(Map.of(
                                ":reservationId", DynamoDbMapper.str((reservationId))
                        ))
                        .build();

                ScanResponse scanOrderResponse = dynamoDB.scan(scanOrderRequest);

                Integer preOrder = scanOrderResponse.items().size();

                ScanRequest scanTableRequest = ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-" + TABLE_NAME_TABLES)
                        .filterExpression("tableId = :tableId")
                        .expressionAttributeValues(Map.of(
                                ":tableId", DynamoDbMapper.str((tableId))
                        ))
                        .build();

                ScanResponse scanTableResponse = dynamoDB.scan(scanTableRequest);

                Map<String, AttributeValue> itemTable = scanTableResponse.items().get(0);
                AttributeValue tableNumberAttr = itemTable.get("tableNumber");
                Integer tableNumber = (tableNumberAttr != null && tableNumberAttr.n() != null)
                        ? Integer.parseInt(tableNumberAttr.n())
                        : 0;

                ScanRequest scanFeedbackRequest = ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-" + TABLE_NAME_FEEDBACKS)
                        .filterExpression("reservationId = :reservationId")
                        .expressionAttributeValues(Map.of(
                                ":reservationId", DynamoDbMapper.str((reservationId))
                        ))
                        .build();

                ScanResponse scanFeedbackResponse = dynamoDB.scan(scanFeedbackRequest);

                List<FeedbackInformation> feedbacks = new ArrayList<>();

                for(var feedbackItem : scanFeedbackResponse.items()){
                    String feedbackId = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "feedbackId");
                    String comment = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "comment");
                    String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "createdAt");
                    String firstName = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "firstName");
                    String lastName = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "lastName");
                    Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isAnonymous");
                    Boolean isModerated = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isModerated");
                    String locationId = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "locationId");
                    Integer rating = DynamoDbAttributeHelper.getIntegerOrNull(feedbackItem, "rating");
                    String type = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "type");

                    feedbacks.add(new FeedbackInformation(
                            feedbackId,
                            comment,
                            createdAt,
                            firstName,
                            isAnonymous,
                            isModerated,
                            lastName,
                            locationId,
                            rating,
                            type
                    ));
                }
                String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");

                ScanRequest scanAddressRequest = ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-" + TABLE_NAME_LOCATIONS)
                        .filterExpression("locationId = :locationId")
                        .expressionAttributeValues(Map.of(
                                ":locationId", DynamoDbMapper.str((locationId))
                        ))
                        .build();

                ScanResponse scanAddressResponse = dynamoDB.scan(scanAddressRequest);

                String locationAddress = "";
                if (!scanAddressResponse.items().isEmpty()) {
                    locationAddress = DynamoDbAttributeHelper.getStringOrEmpty(scanAddressResponse.items().get(0), "address");
                }

                reservations.add(new ReservationDetailResponse(
                        reservationId,
                        status,
                        locationAddress,
                        locationId,
                        tableNumber,
                        date,
                        timeSlot,
                        guestsNumber,
                        preOrder,
                        waiterId,
                        feedbacks
                ));
            }
            return createSimpleResponse(200, Map.of("reservations", reservations), objectMapper, HEADERS);
        } catch (NullPointerException e) {
            return createSimpleResponse(400, Map.of("message", "Missing token"), objectMapper, HEADERS);
        } catch (InvalidTokenException | ExpiredTokenException e) {
            return createSimpleResponse(401, Map.of("message", "Expired or invalid token"), objectMapper, HEADERS);
        } catch (Exception e){
            context.getLogger().log("ERROR: " + e.getClass() + " -> " + e.getMessage());
            return createSimpleResponse(400, Map.of("message", "Bad request"), objectMapper, HEADERS);
        }
    }
}