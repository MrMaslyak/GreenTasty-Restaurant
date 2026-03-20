package com.restaurantbackendapp.model.parser;

import com.restaurantbackendapp.model.query.ReservationsQuery;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

public class ReservationsQueryParser {
    private ReservationsQueryParser() {
    }

    public static ReservationsQuery parse(Map<String, String> params) {
        Integer tableNumber = null;
        if (params.containsKey("tableNumber")) {
            try {
                tableNumber = Integer.parseInt(params.get("tableNumber"));
                if (tableNumber <= 0) {
                    throw new IllegalArgumentException("Table number must be a positive integer.");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid number format for tableNumber.");
            }
        }

        LocalDate date = null;
        if (params.containsKey("date")) {
            try {
                date = LocalDate.parse(params.get("date"));
            } catch (DateTimeException e) {
                throw new IllegalArgumentException("Invalid date format.");
            }
        }

        LocalTime time = null;
        if (params.containsKey("time")) {
            try {
                time = LocalTime.parse(params.get("time"));
            } catch (DateTimeException e) {
                throw new IllegalArgumentException("Invalid time format.");
            }
        }

        return new ReservationsQuery(date, time, tableNumber);
    }
}
