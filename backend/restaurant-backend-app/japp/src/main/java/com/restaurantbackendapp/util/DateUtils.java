package com.restaurantbackendapp.util;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Set;

public class DateUtils {

    /**
     * Check if a date is in the past
     *
     * @param date     Date to check
     * @param timeFrom Time to check
     * @return True if the date and time has already passed, false otherwise
     */

    private static final LocalTime OPENING_TIME = LocalTime.of(10, 0);
    private static final LocalTime CLOSING_TIME = LocalTime.of(22, 0);

    @Deprecated
    public static boolean isDateInPast(String date, String timeFrom) {
        OffsetDateTime requestedStart = OffsetDateTime.of(
                LocalDate.parse(date),
                LocalTime.parse(timeFrom),
                ZoneOffset.UTC
        );
        return requestedStart.isBefore(OffsetDateTime.now(ZoneOffset.UTC));
    }

    public static boolean isValidDateTimeFormat(String date, String timeFrom, String timeTo) {
        try {
            LocalDate.parse(date);
            LocalTime.parse(timeFrom);
            LocalTime.parse(timeTo);
            return true;
        } catch (DateTimeParseException | NullPointerException e) {
            return false;
        }
    }

    public static boolean isTimeRangeValid(String timeFrom, String timeTo) {
        try {
            LocalTime start = LocalTime.parse(timeFrom);
            LocalTime end = LocalTime.parse(timeTo);

            // 1. Перевірка робочих годин (відкриття о 10:00, закриття о 22:00)
            if (start.isBefore(OPENING_TIME) || end.isAfter(CLOSING_TIME)) {
                return false;
            }

            if (start.getMinute() % 15 != 0) {
                return false;
            }

            if (!start.plusMinutes(90).equals(end)) {
                return false;
            }

            return true;

        } catch (DateTimeParseException | NullPointerException e) {
            return false;
        }
    }

    public static boolean isDateInPast(LocalDate date, LocalTime timeFrom) {
        OffsetDateTime requestedStart = OffsetDateTime.of(
                date,
                timeFrom,
                ZoneOffset.UTC
        );
        return requestedStart.isBefore(OffsetDateTime.now(ZoneOffset.UTC));
    }

}
