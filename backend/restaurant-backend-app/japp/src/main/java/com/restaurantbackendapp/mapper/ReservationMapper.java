package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Reservation;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.HashMap;
import java.util.Map;

public class ReservationMapper {
    private ReservationMapper() {
    }

    public static Map<String, AttributeValue> toAttributeValue(Reservation reservation) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", DynamoDbMapper.str(reservation.reservationId));
        item.put("customerId", DynamoDbMapper.str(reservation.customerId));
        item.put("locationId", DynamoDbMapper.str(reservation.locationId));
        item.put("tableId", DynamoDbMapper.str(reservation.tableId));
        item.put("startTime", DynamoDbMapper.str(reservation.startTime));
        item.put("endTime", DynamoDbMapper.str(reservation.endTime));
        item.put("status", DynamoDbMapper.str(reservation.status.toString()));
        item.put("createdAt", DynamoDbMapper.str(reservation.createdAt));
        item.put("createdBy", DynamoDbMapper.str(reservation.createdBy));
        item.put("isAnonymous", DynamoDbMapper.bool(Boolean.TRUE.equals(reservation.isAnonymous)));

        if (reservation.waiterId != null) {
            item.put("waiterId", DynamoDbMapper.str(reservation.waiterId));
        }
        if (reservation.guestsCount != null) {
            item.put("guestsCount", DynamoDbMapper.num(reservation.guestsCount.toString()));
        }

        return item;
    }
}

