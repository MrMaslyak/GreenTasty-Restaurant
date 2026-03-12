package com.restaurantbackendapp.model.parser;

import com.restaurantbackendapp.model.query.TableAvailabilityQuery;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class TableAvailabilityQueryParser {
    private TableAvailabilityQueryParser() {
    }

    public static TableAvailabilityQuery parse(Map<String, String> params, int openingHour, int closingHour, int slotDurationMin) throws IllegalArgumentException, DateTimeException {
        Integer guests = null;
        if (params.containsKey("guests")) {
            String guestsStr = params.get("guests");
            if (guestsStr == null || guestsStr.isBlank()) {
                throw new IllegalArgumentException("Guests parameter must be not blank.");
            }
            try {
                guests = Integer.parseInt(guestsStr);
                if (guests <= 0) {
                    throw new IllegalArgumentException("Number of guests must be a positive integer.");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid number format for guests.");
            }
        }

        String location = null;
        if (params.containsKey("locationId")) {
            location = params.get("locationId");
            if (location == null || location.isBlank()) {
                throw new IllegalArgumentException("Invalid ID format for locationId.");
            }
        }

        LocalDate date = null;
        if (params.containsKey("date")) {
            String dateStr = params.get("date");
            if (dateStr == null || dateStr.isBlank()) {
                throw new IllegalArgumentException("Date must be not blank.");
            }
            date = LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE);
        }

        LocalTime startTime = null;
        LocalTime endTime = null;
        if (params.containsKey("timeFrom") || params.containsKey("timeTo")) {
            String timeFromStr = params.get("timeFrom");
            String timeToStr = params.get("timeTo");

            if (timeFromStr == null || timeFromStr.isBlank() || timeToStr == null || timeToStr.isBlank()) {
                throw new IllegalArgumentException("Both timeFrom and timeTo must be provided and not blank.");
            }

            try {
                startTime = LocalTime.parse(timeFromStr, DateTimeFormatter.ofPattern("HH:mm"));
                endTime = LocalTime.parse(timeToStr, DateTimeFormatter.ofPattern("HH:mm"));
            } catch (Exception e) {
                throw new IllegalArgumentException("Time must be in valid HH:mm format.");
            }

            if (!endTime.isAfter(startTime)) {
                throw new IllegalArgumentException("timeTo must be strictly after timeFrom.");
            }

            if (isOutsideWorkingHours(startTime.getHour(), openingHour, closingHour)) {
                var errorMsg = String.format("Start time must be after %d:00 and before %d:00.", openingHour, closingHour);
                throw new IllegalArgumentException(errorMsg);
            }

            if (isOutsideWorkingHours(endTime.getHour(), openingHour, closingHour)) {
                var errorMsg = String.format("End time must be after %d:00 and before %d:00.", openingHour, closingHour);
                throw new IllegalArgumentException(errorMsg);
            }
        }

        return new TableAvailabilityQuery(location, guests, date, startTime, endTime);
    }

    private static boolean isOutsideWorkingHours(int hour, int openingHour, int closingHour) {
        return hour < openingHour || hour >= closingHour;
    }
}
