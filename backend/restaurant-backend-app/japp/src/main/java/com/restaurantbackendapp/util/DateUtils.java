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

    // Зберігаємо дозволені слоти у Set для швидкого пошуку
    private static final Set<String> ALLOWED_TIME_SLOTS = Set.of(
            "10:00-11:30",
            "11:45-13:15",
            "13:30-15:00",
            "15:15-16:45",
            "17:00-18:30",
            "18:45-20:15",
            "20:30-22:00"
    );

    // Форматер для приведення часу до стандарту "HH:mm"
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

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

            String requestedSlot = start.format(TIME_FORMATTER) + "-" + end.format(TIME_FORMATTER);

            return ALLOWED_TIME_SLOTS.contains(requestedSlot);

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
