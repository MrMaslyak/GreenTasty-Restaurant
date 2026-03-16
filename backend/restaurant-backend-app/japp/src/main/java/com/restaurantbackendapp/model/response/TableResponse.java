package com.restaurantbackendapp.model.response;

import java.util.List;

public record TableResponse(
        String tableId,
        Integer tableNumber,
        String locationId,
        String locationAddress,
        String locationImgUrl,
        Integer capacity,
        List<String> availableSlots
) {
}
