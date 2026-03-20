package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.request.ReservationRequest;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;
import com.restaurantbackendapp.util.DateUtils;
import com.restaurantbackendapp.util.RestaurantConstants;

import javax.inject.Inject;
import java.nio.file.AccessDeniedException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final TableRepository tableRepository;
    private final FeedbackRepository feedbackRepository;
    private final LocationRepository locationRepository;

    @Inject
    public ReservationService(ReservationRepository reservationRepository,
                              TableRepository tableRepository,
                              FeedbackRepository feedbackRepository,
                              LocationRepository locationRepository) {
        this.reservationRepository = reservationRepository;
        this.tableRepository = tableRepository;
        this.feedbackRepository = feedbackRepository;
        this.locationRepository = locationRepository;
    }

    public List<ReservationDetailResponse> getReservations(String email, UserRole role, ReservationsQuery query) throws ItemNotFoundException {
        List<Reservation> reservations;

        //TODO: this probably should be a STRATEGY
        switch (role) {
            case WAITER -> {
                if (query.date() != null && query.time() != null) {
                    reservations = reservationRepository.findByWaiterIdAndDateTime(email, query.date(), query.time());
                } else if (query.date() != null) {
                    reservations = reservationRepository.findByWaiterIdAndDate(email, query.date());
                } else if (query.time() != null) {
                    // Assume today's date
                    var date = LocalDate.now();
                    reservations = reservationRepository.findByWaiterIdAndDateTime(email, date, query.time());
                } else {
                    reservations = reservationRepository.findByWaiterId(email);
                }
            }
            case CUSTOMER -> reservations = reservationRepository.findByCustomerId(email);
            default -> throw new IllegalArgumentException("Only searching for roles CUSTOMER and WAITER is supported.");
        }

        var reservationDetails = getReservationDetails(reservations);
        // Apply tableNumber filtering only for waiters
        if (role == UserRole.WAITER && query.tableNumber() != null) {
            reservationDetails = reservationDetails.stream()
                    .filter(r -> query.tableNumber().equals(r.tableNumber()))
                    .toList();
        }
        return reservationDetails;
    }

    private List<ReservationDetailResponse> getReservationDetails(List<Reservation> reservations) throws ItemNotFoundException {
        List<ReservationDetailResponse> result = new ArrayList<>();

        var locationAddressCache = new HashMap<String, String>();
        var tableCache = new HashMap<String, RestaurantTable>();
        for (var reservation : reservations) {
            RestaurantTable table;
            if (tableCache.containsKey(reservation.tableId)) {
                table = tableCache.get(reservation.tableId);
            } else {
                table = tableRepository.findById(reservation.tableId)
                        .orElseThrow(() -> new ItemNotFoundException("Table not found"));
                tableCache.put(reservation.tableId, table);
            }

            locationAddressCache.computeIfAbsent(reservation.locationId, locationRepository::getLocationAddressById);

            Integer tableNumber = table.tableNumber;
            List<FeedbackInformation> feedbacks = feedbackRepository.getFeedbacksByReservationId(reservation.reservationId);
            Integer tableCapacity = table.capacity;
            //TODO: actually fetch orders
            int preOrder = 0;
            String date = extractDate(reservation.startTime);
            String startTime = extractTime(reservation.startTime);
            String endTime = extractTime(reservation.endTime);
            String timeSlot = startTime + " - " + endTime;

            ReservationDetailResponse response = new ReservationDetailResponse(
                    reservation.reservationId,
                    reservation.status,
                    locationAddressCache.get(reservation.locationId),
                    reservation.locationId,
                    tableNumber,
                    date,
                    timeSlot,
                    reservation.guestsCount,
                    tableCapacity,
                    preOrder,
                    reservation.waiterId,
                    feedbacks
            );

            result.add(response);
        }
        return result;
    }

    public CreateReservationResponse createReservation(String customerId, ReservationRequest req)
            throws ItemNotFoundException {

        if (req.locationId == null || req.tableNumber == null ||
                req.date == null || req.timeFrom == null || req.timeTo == null || req.guestsNumber == null) {
            throw new IllegalArgumentException("Missing required fields in reservation request");
        }
        int parsedNumber;
        try {
            Integer.parseInt(req.tableNumber);
            parsedNumber = Integer.parseInt(req.guestsNumber);
            if (parsedNumber <= 0) {
                throw new NumberFormatException("guestsNumber must be a valid positive number");
            }
        } catch (NumberFormatException e) {
            throw new NumberFormatException("tableNumber must be a valid number");
        }


        if (!DateUtils.isValidDateTimeFormat(req.date, req.timeFrom, req.timeTo)) {
            throw new IllegalArgumentException("Invalid date or time format. Expected YYYY-MM-DD and HH:mm");
        }

        if (DateUtils.isDateInPast(req.date, req.timeFrom)) {
            throw new IllegalArgumentException("Reservation time cannot be in the past");
        }

        if (!DateUtils.isTimeRangeValid(req.timeFrom, req.timeTo)) {
            throw new IllegalArgumentException("timeTo must be after timeFrom");
        }

        RestaurantTable table = tableRepository.findByLocationAndNumber(req.locationId, req.tableNumber)
                .orElseThrow(() -> new ItemNotFoundException(
                        "Table not found for locationId: " + req.locationId + " and tableNumber: " + req.tableNumber));

        if (table.capacity != null && parsedNumber > table.capacity) {
            throw new IllegalArgumentException(String.format(
                    "Table %s capacity (%d) is not enough for %d guests",
                    req.tableNumber, table.capacity, parsedNumber));
        }

        if (reservationRepository.hasConflictCreation(table.tableId, req.date, req.timeFrom, req.timeTo)) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        String reservationId = UUID.randomUUID().toString();
        Reservation reservation = new Reservation(
                reservationId,
                customerId,
                table.waiterId,
                table.tableId,
                table.locationId,
                parsedNumber,
                req.date + "T" + req.timeFrom + ":00Z",
                req.date + "T" + req.timeTo + ":00Z",
                ReservationStatus.RESERVED,
                false,
                UserRole.CUSTOMER,
                DynamoDbMapper.now()
        );

        reservationRepository.save(reservation);

        return new CreateReservationResponse(
                reservationId,
                customerId,
                reservation.waiterId,
                reservation.tableId,
                req.date,
                req.timeFrom + "-" + req.timeTo,
                reservation.guestsCount,
                reservation.status
        );
    }

    public UpdateReservationResponse updateReservation(String reservationId, String callerId, UpdateReservationHandler.UpdateFields fields)
            throws ItemNotFoundException, AccessDeniedException {

        Reservation existing = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ItemNotFoundException("Reservation not found"));

        if (!callerId.equals(existing.customerId) && !callerId.equals(existing.waiterId)) {
            throw new AccessDeniedException("Access denied");
        }

        if (existing.status != ReservationStatus.RESERVED) {
            throw new IllegalArgumentException("Only reservations with status RESERVED can be modified");
        }

        //FIXME: NullPointerException if a field is missing
        LocalTime timeFrom = parseTime(fields.timeFrom());
        LocalTime timeTo = timeFrom.plusMinutes(RestaurantConstants.TIME_TO_EAT_MIN);

        LocalTime opening = LocalTime.of(RestaurantConstants.WORK_START_HOUR, 0);
        LocalTime closing = LocalTime.of(RestaurantConstants.WORK_END_HOUR, 0);

        if (timeFrom.isBefore(opening)) {
            throw new IllegalArgumentException("Reservation start time cannot be before opening hours (10:00).");
        }
        if (timeTo.isAfter(closing) || timeTo.isBefore(timeFrom)) {
            throw new IllegalArgumentException("Reservation duration exceeds closing time (22:00).");
        }

        int guests;
        try {
            guests = Integer.parseInt(fields.guestsNumber());
            if (guests <= 0) throw new IllegalArgumentException("Guests count must be a positive number.");
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Guests count must be a valid number.");
        }

        String date = extractDate(existing.startTime);
        String timeToStr = timeTo.format(DateTimeFormatter.ofPattern("HH:mm"));

        if (isTooLateToModify(date, fields.timeFrom())) {
            throw new IllegalArgumentException("Modification is not allowed less than 30 minutes before reservation time");
        }

        if (reservationRepository.hasConflictUpdate(reservationId, existing.tableId, date, fields.timeFrom(), timeToStr)) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        RestaurantTable table = tableRepository.findById(existing.tableId)
                .orElseThrow(() -> new ItemNotFoundException("Table not found"));

        if (table.capacity != null && guests > table.capacity) {
            throw new IllegalArgumentException("Table capacity is not enough");
        }

        String locationAddress = locationRepository.getLocationAddressById(table.locationId);

        reservationRepository.update(reservationId, date, fields.timeFrom(), timeToStr, String.valueOf(guests));

        return new UpdateReservationResponse(
                reservationId,
                locationAddress,
                existing.customerId,
                existing.waiterId,
                existing.tableId,
                table.tableNumber,
                date,
                fields.timeFrom() + "-" + timeToStr,
                guests,
                existing.status
        );
    }

    public Reservation cancelReservation(String reservationId, String callerEmail)
            throws ItemNotFoundException, AccessDeniedException {

        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ItemNotFoundException("Reservation not found"));

        if (!callerEmail.equals(reservation.customerId) && !callerEmail.equals(reservation.waiterId)) {
            throw new AccessDeniedException("You are not allowed to cancel this reservation");
        }

        if (reservation.status != ReservationStatus.RESERVED) {
            throw new IllegalStateException("Only reservations with status RESERVED can be cancelled");
        }

        LocalDateTime reservationStart = LocalDateTime.parse(
                reservation.startTime, DateTimeFormatter.ISO_DATE_TIME
        );
        if (LocalDateTime.now().isAfter(reservationStart.minusMinutes(30))) {
            throw new IllegalArgumentException("Cancellation is not allowed less than 30 minutes before reservation time");
        }

        reservationRepository.updateStatus(reservationId, ReservationStatus.CANCELED.name());

        return new Reservation(
                reservation.reservationId,
                reservation.customerId,
                reservation.waiterId,
                reservation.tableId,
                reservation.locationId,
                reservation.guestsCount,
                reservation.startTime,
                reservation.endTime,
                ReservationStatus.CANCELED,
                reservation.isAnonymous,
                reservation.createdBy,
                reservation.createdAt
        );
    }

    // ── private helpers ────────────────────────────────────────────────────────

    private boolean isTooLateToModify(String date, String timeFrom) {
        LocalDateTime reservationStart = LocalDateTime.of(
                LocalDate.parse(date),
                LocalTime.parse(timeFrom, DateTimeFormatter.ofPattern("HH:mm"))
        );
        return LocalDateTime.now().isAfter(reservationStart.minusMinutes(30));
    }

    private static String extractDate(String dateTime) {
        if (dateTime == null) {
            return "";
        }
        int tIndex = dateTime.indexOf('T');
        return tIndex > 0 ? dateTime.substring(0, tIndex) : dateTime;
    }

    private static String extractTime(String dateTime) {
        if (dateTime == null) {
            return "";
        }
        int tIndex = dateTime.indexOf('T');
        return (tIndex >= 0 && tIndex + 1 < dateTime.length()) ? dateTime.substring(tIndex + 1) : "";
    }

    private LocalTime parseTime(String time) {
        try {
            return LocalTime.parse(time, DateTimeFormatter.ofPattern("HH:mm"));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("timeFrom must be in a valid HH:mm format.");
        }
    }
}