package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.UpdateReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.ReservationDetailResponseMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.request.ReservationRequest;
import com.restaurantbackendapp.model.response.*;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.TableRepository;

import javax.inject.Inject;
import java.nio.file.AccessDeniedException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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

    public List<ReservationDetailResponse> getReservations(String customerEmail) throws ItemNotFoundException {
        List<Reservation> reservations = reservationRepository.findByCustomerId(customerEmail);
        List<ReservationDetailResponse> result = new ArrayList<>();

        for (Reservation reservation : reservations) {
            RestaurantTable table = tableRepository.findById(reservation.tableId)
                    .orElseThrow(() -> new ItemNotFoundException("Table not found"));
            String locationAddress = locationRepository.getLocationAddressById(reservation.locationId);
            Integer tableNumber = table.tableNumber;
            List<FeedbackInformation> feedbacks = feedbackRepository.getFeedbacksByReservationId(reservation.reservationId);
            Integer tableCapacity = table.capacity;
            int preOrder = 0;
            String date = extractDate(reservation.startTime);
            String startTime = extractTime(reservation.startTime);
            String endTime = extractTime(reservation.endTime);
            String timeSlot = startTime + " - " + endTime;

            ReservationDetailResponse response = new ReservationDetailResponse(
                    reservation.reservationId,
                    reservation.status,
                    locationAddress,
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

        if (isTooLateToModify(fields.date(), fields.timeFrom())) {
            throw new IllegalArgumentException("Modification is not allowed less than 30 minutes before reservation time");
        }

        if (reservationRepository.hasConflict(reservationId, existing.tableId, fields.date(), fields.timeFrom(), fields.timeTo())) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        RestaurantTable table = tableRepository.findById(existing.tableId)
                .orElseThrow(() -> new ItemNotFoundException("Table not found"));

        if (table.capacity < Integer.parseInt(fields.guests())) {
            throw new IllegalArgumentException("Table capacity is not enough");
        }

        String locationAddress = locationRepository.getLocationAddressById(table.locationId);

        reservationRepository.update(reservationId, fields);

        return new UpdateReservationResponse(
                reservationId,
                locationAddress,
                existing.customerId,
                existing.waiterId,
                existing.tableId,
                table.tableNumber,
                fields.date(),
                fields.timeFrom() + "-" + fields.timeTo(),
                Integer.parseInt(fields.guests()),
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

    public CreateReservationResponse createReservation(String customerId, ReservationRequest req, int parsedGuestsNumber)
            throws ItemNotFoundException {

        RestaurantTable table = tableRepository.findByLocationAndNumber(req.locationId, req.tableNumber)
                .orElseThrow(() -> new ItemNotFoundException(
                        "Table not found for locationId: " + req.locationId + " and tableNumber: " + req.tableNumber));

        if (table.capacity != null && parsedGuestsNumber > table.capacity) {
            throw new IllegalArgumentException(String.format(
                    "Table %s capacity (%d) is not enough for %d guests",
                    req.tableNumber, table.capacity, parsedGuestsNumber));
        }

        if (reservationRepository.hasConflict(null, table.tableId, req.date, req.timeFrom, req.timeTo)) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        String reservationId = UUID.randomUUID().toString();
        Reservation reservation = new Reservation(
                reservationId,
                customerId,
                table.waiterId,
                table.tableId,
                table.locationId,
                parsedGuestsNumber,
                req.date + "T" + req.timeFrom + ":00Z",
                req.date + "T" + req.timeTo + ":00Z",
                ReservationStatus.RESERVED,
                false,
                "Customer",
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
}