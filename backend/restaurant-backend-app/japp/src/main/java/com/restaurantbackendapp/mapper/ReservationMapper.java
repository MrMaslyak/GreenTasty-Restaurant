package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.ReservationStatus;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import org.joda.time.DateTime;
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
        //WARNING: we persist only CANCELED/RESERVED in the database, other statuses will be ignored
        ReservationStatus status = reservation.status == ReservationStatus.CANCELED ? ReservationStatus.CANCELED : ReservationStatus.RESERVED;
        item.put("status", DynamoDbMapper.str(status.toString()));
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

    public static Reservation fromAttributeValue(Map<String, AttributeValue> item) {
        String reservationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "reservationId");
        String customerId = DynamoDbAttributeHelper.getStringOrEmpty(item, "customerId");
        String locationId = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
        String tableId = DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId");
        String startTime = DynamoDbAttributeHelper.getStringOrEmpty(item, "startTime");
        String endTime = DynamoDbAttributeHelper.getStringOrEmpty(item, "endTime");
        String statusStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "status");
        ReservationStatus status = ReservationStatus.valueOf(statusStr);
        String createdAt = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdAt");
        String createdBy = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdBy");
        Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(item, "isAnonymous");

        String waiterId = item.containsKey("waiterId") ? DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId") : null;
        Integer guestsCount = item.containsKey("guestsCount") ? DynamoDbAttributeHelper.getIntegerOrNull(item, "guestsCount") : null;

        if (status != ReservationStatus.CANCELED) {
            var start = DateTime.parse(startTime);
            var end = DateTime.parse(endTime);
            status = deriveStatus(start, end);
        }

        return new Reservation(reservationId, customerId, waiterId, tableId,
                locationId, guestsCount, startTime, endTime,
                status, isAnonymous, createdBy, createdAt);
    }

    private static ReservationStatus deriveStatus(DateTime startTime, DateTime endTime) {
        if (startTime.isBeforeNow() && endTime.isAfterNow() || startTime.isEqualNow()) {
            return ReservationStatus.IN_PROGRESS;
        }
        if (endTime.isBeforeNow()) {
            return ReservationStatus.FINISHED;
        }
        return ReservationStatus.RESERVED;
    }
}
