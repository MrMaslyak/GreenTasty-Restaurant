package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.OrderInformation;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.JWTUtil;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetReservationHandler implements RouteHandler {

    private static final String TABLE_NAME_RESERVATIONS = "Reservations";
    private static final String TABLE_NAME_ORDERS = "Orders";
    private static final String TABLE_NAME_FEEDBACKS = "Feedback";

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

            if(scanResponse.count() == 0){
                return createSimpleResponse(200, "{}", objectMapper, HEADERS);
            }

            List<ReservationDetailResponse> reservations = new ArrayList<>();

            for(var item : scanResponse.items()){
                String reservationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "reservationId");
                String status = DynamoDbAttributeHelper.getStringOrEmpty(item, "status");
                String locationAddress = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationAddress");
                String[] dateWithTime = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime").split("T");
                String date = dateWithTime[0];
                String startTime = dateWithTime[1].substring(0, dateWithTime[1].length() - 4);
                String[] endTimeWithDate = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime").split("T");
                String endTime = endTimeWithDate[1].substring(0, endTimeWithDate[1].length() - 4);
                String timeSlot = startTime + " - " + endTime;
                Integer guestsNumber = DynamoDbAttributeHelper.getIntegerOrNull(item, "guestsCount");

                ScanRequest scanOrderRequest = ScanRequest.builder()
                        .tableName(TABLE_PREFIX + "-" + TABLE_NAME_ORDERS)
                        .filterExpression("reservationId = :reservationId")
                        .expressionAttributeValues(Map.of(
                                ":reservationId", DynamoDbMapper.str((reservationId))
                        ))
                        .build();

                ScanResponse scanOrderResponse = dynamoDB.scan(scanOrderRequest);

                List<OrderInformation> preOrder = new ArrayList<>();

                for(var orderItem : scanOrderResponse.items()){
                    String orderId = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "orderId");
                    String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "createdAt");
                    String completedAt = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "completedAt");
                    String dishes = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "dishes");
                    String orderStatus = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "status");
                    String totalPrice = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "totalPrice");
                    String waiterId = DynamoDbAttributeHelper.getStringOrEmpty(orderItem, "waiterId");

                    preOrder.add(new OrderInformation(
                            orderId,
                            createdAt,
                            completedAt,
                            dishes,
                            orderStatus,
                            totalPrice,
                            waiterId
                    ));
                }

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
                    Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isAnonymous");
                    Boolean isModerated = DynamoDbAttributeHelper.getBooleanOrNull(feedbackItem, "isModerated");
                    String lastName = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "lastName");
                    String locationId = DynamoDbAttributeHelper.getStringOrEmpty(feedbackItem, "locationId");
                    Integer rating = DynamoDbAttributeHelper.getIntegerOrNull(feedbackItem, "");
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
                
                reservations.add(new ReservationDetailResponse(
                        reservationId,
                        status,
                        locationAddress,
                        date,
                        timeSlot,
                        guestsNumber,
                        preOrder,
                        feedbacks
                ));
            }
            return createSimpleResponse(200, reservations, objectMapper, HEADERS);
        }
        catch (Exception e){
            context.getLogger().log("ERROR: " + e.getClass() + " -> " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);

        }
    }
}
