package com.restaurantbackendapp.mapper;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReservationMapperTest {

    @Test
    void toAttributeValueShouldPersistLifecycleStatusesAsIs() {
        Reservation reservation = new Reservation(
                "res-1",
                "customer-1",
                "waiter-1",
                "table-1",
                "loc-1",
                2,
                "2026-04-10T10:00:00Z",
                "2026-04-10T11:30:00Z",
                ReservationStatus.IN_PROGRESS,
                false,
                UserRole.CUSTOMER,
                OffsetDateTime.now().toString()
        );

        Map<String, AttributeValue> item = ReservationMapper.toAttributeValue(reservation);

        assertEquals("IN_PROGRESS", item.get("status").s());
    }

    @Test
    void fromAttributeValueShouldKeepServiceProvidedStatus() {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("reservationId", AttributeValue.builder().s("res-2").build());
        item.put("customerId", AttributeValue.builder().s("customer-1").build());
        item.put("waiterId", AttributeValue.builder().s("waiter-1").build());
        item.put("tableId", AttributeValue.builder().s("table-1").build());
        item.put("locationId", AttributeValue.builder().s("loc-1").build());
        item.put("guestsCount", AttributeValue.builder().n("2").build());
        item.put("startTime", AttributeValue.builder().s("2026-04-10T10:00:00Z").build());
        item.put("endTime", AttributeValue.builder().s("2026-04-10T11:30:00Z").build());
        item.put("status", AttributeValue.builder().s("SERVICE_PROVIDED").build());
        item.put("isAnonymous", AttributeValue.builder().bool(false).build());
        item.put("createdBy", AttributeValue.builder().s("CUSTOMER").build());
        item.put("createdAt", AttributeValue.builder().s("2026-04-09T10:00:00Z").build());

        Reservation reservation = ReservationMapper.fromAttributeValue(item);

        assertEquals(ReservationStatus.SERVICE_PROVIDED, reservation.status);
    }
}

