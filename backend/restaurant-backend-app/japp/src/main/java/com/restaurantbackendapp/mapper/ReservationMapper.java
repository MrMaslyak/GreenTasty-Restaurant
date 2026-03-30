package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
        //WARNING: we persist only CANCELED/RESERVED/FINISHED in the database, other statuses will be ignored
        ReservationStatus status = statusToDBFormat(reservation.status);
        item.put("status", DynamoDbMapper.str(status.toString()));
        item.put("createdAt", DynamoDbMapper.str(reservation.createdAt));
        item.put("createdBy", DynamoDbMapper.str(reservation.createdBy.toString()));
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
        String createdByStr = DynamoDbAttributeHelper.getStringOrEmpty(item, "createdBy");
        UserRole createdBy = UserRole.valueOf(createdByStr.toUpperCase());
        Boolean isAnonymous = DynamoDbAttributeHelper.getBooleanOrNull(item, "isAnonymous");

        String waiterId = DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId");
        Integer guestsCount = DynamoDbAttributeHelper.getIntegerOrNull(item, "guestsCount");


        if (status != ReservationStatus.CANCELED && status != ReservationStatus.FINISHED) {
            var start = LocalDateTime.parse(startTime, DateTimeFormatter.ISO_DATE_TIME);
            var end = LocalDateTime.parse(endTime, DateTimeFormatter.ISO_DATE_TIME);
            status = deriveStatus(start, end);
        }

        return new Reservation(reservationId, customerId, waiterId, tableId,
                locationId, guestsCount, startTime, endTime,
                status, isAnonymous, createdBy, createdAt);
    }

    private static ReservationStatus deriveStatus(LocalDateTime startTime, LocalDateTime endTime) {
        var now = LocalDateTime.now();
        if (startTime.isBefore(now) && endTime.isAfter(now) || startTime.isEqual(now)) {
            return ReservationStatus.IN_PROGRESS;
        }
        if (endTime.isBefore(now)) {
            return ReservationStatus.SERVICE_PROVIDED;
        }
        return ReservationStatus.RESERVED;
    }

    /**
     * Translate status to a value that can be stored in the database
     * WARNING: we persist only CANCELED/RESERVED/FINISHED in the database, other statuses will be converted to RESERVED
     *
     * @param initial the status to process
     * @return RESERVED if status is IN_PROGRESS or SERVICE_PROVIDED, initial value otherwise
     */
    private static ReservationStatus statusToDBFormat(ReservationStatus initial) {
        if (initial == ReservationStatus.IN_PROGRESS || initial == ReservationStatus.SERVICE_PROVIDED) {
            return ReservationStatus.RESERVED;
        }
        return initial;
    }
}
