package com.restaurantbackendapp.model.query;

import java.time.LocalDate;
import java.time.LocalTime;

public record TableAvailabilityQuery(String locationId, Integer guests, LocalDate date, LocalTime from, LocalTime to) {
}
