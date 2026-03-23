package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.enums.ClientType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.List;
import java.util.Map;

public class ReservationDetailResponseMapper {
    private ReservationDetailResponseMapper() {
    }

    public static ReservationDetailResponse fromAttributeValue(
            Map<String, AttributeValue> reservationItem,
            String locationAddress,
            Integer tableNumber,
            Integer tableCapacity,
            Integer preOrder,
            String clientName,
            ClientType clientType,
            List<FeedbackInformation> feedbacks
    ) {
        var reservation = ReservationMapper.fromAttributeValue(reservationItem);

        String date = extractDate(reservation.startTime);
        String startTime = extractTime(reservation.startTime);
        String endTime = extractTime(reservation.endTime);
        String timeSlot = startTime + " - " + endTime;

        return new ReservationDetailResponse(
                reservation.reservationId,
                reservation.status,
                locationAddress,
                reservation.locationId,
                tableNumber,
                date,
                timeSlot,
                reservation.guestsCount,
                preOrder,
                tableCapacity,
                reservation.waiterId,
                clientType,
                clientName,
                feedbacks
        );
    }

    private static String extractDate(String dateTime) {
        if (dateTime == null) {
            return "";
        }
        int tIndex = dateTime.indexOf('T');
        return tIndex > 0 ? dateTime.substring(0, tIndex) : dateTime;
    }

    private static String extractTime(String dateTime) {
        if (dateTime == null) {
            return "";
        }
        int tIndex = dateTime.indexOf('T');
        return (tIndex >= 0 && tIndex + 1 < dateTime.length()) ? dateTime.substring(tIndex + 1) : "";
    }
}

