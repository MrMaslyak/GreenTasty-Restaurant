package com.restaurantbackendapp.model;

import com.restaurantbackendapp.model.enums.ReportType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;

/**
 * Represents a report object in Reports table
 *
 * @param locationId          locationId of the report
 * @param timestamp           report timestamp (ISO8601)
 * @param waiterId            waiterId (email)
 * @param waiterName          waiter's name (first name + last name)
 * @param reportType          report type
 * @param orderSum            order sum (only for ORDER type)
 * @param feedbackRating      (from CUISINE_EXPERIENCE for ORDER, from SERVICE_RESERVATION for RESERVATION)
 * @param reservationDuration reservation duration in minutes
 */
public record Report(@NonNull String locationId,
                     @NonNull LocalDateTime timestamp,
                     @NonNull String waiterId,
                     @NonNull String waiterName,
                     @NonNull ReportType reportType,
                     @Nullable Double orderSum,
                     @Nullable Integer feedbackRating,
                     @Nullable Integer reservationDuration) {
}
