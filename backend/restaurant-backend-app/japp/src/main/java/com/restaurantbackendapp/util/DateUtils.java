package com.restaurantbackendapp.util;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public class DateUtils {

    /**
     * Check if a date is in the past
     *
     * @param date     Date to check
     * @param timeFrom Time to check
     * @return True if the date and time has already passed, false otherwise
     */
    @Deprecated
    public static boolean isDateInPast(String date, String timeFrom) {
        OffsetDateTime requestedStart = OffsetDateTime.of(
                LocalDate.parse(date),
                LocalTime.parse(timeFrom),
                ZoneOffset.UTC
        );
        return requestedStart.isBefore(OffsetDateTime.now(ZoneOffset.UTC));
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
