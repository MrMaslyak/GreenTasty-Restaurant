package com.restaurantbackendapp.model.query;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReservationsQuery(LocalDate date, LocalTime time, Integer tableNumber) {
}
