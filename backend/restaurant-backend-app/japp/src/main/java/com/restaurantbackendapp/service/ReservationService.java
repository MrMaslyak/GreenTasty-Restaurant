package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.ClientType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.query.ReservationsQuery;
import com.restaurantbackendapp.model.request.ReservationClientRequest;
import com.restaurantbackendapp.model.request.ReservationWaiterRequest;
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.repository.*;
import com.restaurantbackendapp.service.reservationstrategy.CustomerFetchStrategy;
import com.restaurantbackendapp.service.reservationstrategy.ReservationFetchStrategy;
import com.restaurantbackendapp.service.reservationstrategy.WaiterFetchStrategy;
import com.restaurantbackendapp.util.DateUtils;
import com.restaurantbackendapp.util.RestaurantConstants;

import javax.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final TableRepository tableRepository;
    private final FeedbackRepository feedbackRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;
    private final StaffRepository staffRepository;

    private static final EnumMap<UserRole, ReservationFetchStrategy> fetchStrategies = new EnumMap<>(Map.of(
            UserRole.CUSTOMER, new CustomerFetchStrategy(),
            UserRole.WAITER, new WaiterFetchStrategy()
    ));

    @Inject
    public ReservationService(ReservationRepository reservationRepository,
                              TableRepository tableRepository,
                              FeedbackRepository feedbackRepository,
                              LocationRepository locationRepository,
                              UserRepository userRepository,
                              StaffRepository staffRepository) {
        this.reservationRepository = reservationRepository;
        this.tableRepository = tableRepository;
        this.feedbackRepository = feedbackRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
        this.staffRepository = staffRepository;
    }

    public List<ReservationDetailResponse> getReservations(String email, UserRole role, ReservationsQuery query) throws ItemNotFoundException {
        ReservationFetchStrategy strategy = fetchStrategies.get(role);
        if (strategy == null) {
            throw new IllegalArgumentException("Only searching for roles CUSTOMER and WAITER is supported.");
        }

        List<Reservation> reservations = strategy.fetch(reservationRepository, email, query);

        reservations.sort(Comparator.comparing((Reservation r) -> r.startTime).reversed());

        var reservationDetails = getReservationDetails(reservations);

        return strategy.filterDetails(reservationDetails, query);
    }

    private List<ReservationDetailResponse> getReservationDetails(List<Reservation> reservations) throws ItemNotFoundException {
        List<ReservationDetailResponse> result = new ArrayList<>();

        var locationAddressCache = new HashMap<String, String>();
        var tableCache = new HashMap<String, RestaurantTable>();
        var clientCache = new HashMap<String, String>();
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
            Integer tableCapacity = table.capacity;
            //TODO: actually fetch orders
            int preOrder = 0;
            String date = extractDate(reservation.startTime);
            String startTime = extractTime(reservation.startTime);
            String endTime = extractTime(reservation.endTime);
            String timeSlot = startTime + " - " + endTime;

            ClientType clientType = reservation.createdBy == UserRole.CUSTOMER ? ClientType.CUSTOMER : ClientType.WAITER;

            String clientName = null;
            if (clientCache.containsKey(reservation.customerId)) {
                clientName = clientCache.get(reservation.customerId);
            } else {
                var createdById = reservation.createdBy == UserRole.CUSTOMER ? reservation.customerId : reservation.waiterId;
                Optional<User> optUser = userRepository.findById(createdById);
                if (optUser.isPresent()) {
                    var user = optUser.get();
                    clientName = String.format("%s %s", user.firstName(), user.lastName());
                    clientCache.put(createdById, clientName);
                }
            }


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
                    clientType,
                    clientName
            );

            result.add(response);
        }
        return result;
    }

    public CreateReservationResponse createReservationByCustomer(String customerId, ReservationClientRequest req)
            throws ItemNotFoundException {

        RestaurantTable table = validateAndGetTableForReservation(
                req.locationId, req.tableNumber, req.guestsNumber, req.date, req.timeFrom, req.timeTo
        );

        Reservation reservation = createReservation(customerId, UserRole.CUSTOMER, table, false, req);

        reservationRepository.save(reservation);

        return createReservationResponse(reservation.reservationId, customerId, reservation, req);
    }

    public CreateReservationResponse createReservationByWaiter(ReservationWaiterRequest req) throws ItemNotFoundException, AccessDeniedException {

        if (req.clientType == null) {
            throw new IllegalArgumentException("customerType is required for waiter reservations.");
        }

        RestaurantTable table = validateAndGetTableForReservation(
                req.locationId, req.tableNumber, req.guestsNumber, req.date, req.timeFrom, req.timeTo
        );

        String customerId = UserRole.WAITER.name();

        if (req.clientType == ClientType.CUSTOMER) {
            User user = userRepository.findById(req.customerId)
                    .orElseThrow(() -> new ItemNotFoundException("Customer not found with id: " + req.customerId));
            customerId = user.email();
        }

        boolean isWaiter = req.clientType == ClientType.WAITER;

        Reservation reservation = createReservation(customerId, UserRole.WAITER, table, isWaiter, req);

        reservationRepository.save(reservation);

        return createReservationResponse(reservation.reservationId, customerId, reservation, req);
    }

    public UpdateReservationResponse updateReservation(String reservationId, String callerId,
                                                       UpdateReservationHandler.UpdateFields fields)
            throws ItemNotFoundException, AccessDeniedException {

        if(fields == null)
            throw new IllegalArgumentException("fields is required for reservations.");

        Reservation existing = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ItemNotFoundException("Reservation not found"));

        validateAccess(callerId, existing);

        if (existing.status != ReservationStatus.RESERVED) {
            throw new IllegalArgumentException("Only reservations with status RESERVED can be modified");
        }

        // 1. We no longer require fields.date() since it cannot be changed
        if (fields.timeFrom() == null || fields.timeTo() == null || fields.guestsNumber() == null) {
            throw new IllegalArgumentException("Reservation fields can't be null or empty");
        }

        // 2. Check if the EXISTING reservation is locked (less than 30 mins away)
        LocalDateTime existingStartTime = LocalDateTime.parse(
                existing.startTime, DateTimeFormatter.ISO_DATE_TIME
        );
        if (LocalDateTime.now().isAfter(existingStartTime.minusMinutes(30))) {
            throw new IllegalArgumentException("Modification is not allowed less than 30 minutes before reservation time");
        }

        // 3. Force the date to be the EXISTING date from the database
        String date = extractDate(existing.startTime);
        LocalTime timeFrom = parseTime(fields.timeFrom());
        LocalTime timeTo = timeFrom.plusMinutes(RestaurantConstants.TIME_TO_EAT_MIN);

        // 4. Ensure the newly requested time (on the existing date) is not in the past
        if (DateUtils.isDateInPast(date, fields.timeFrom())) {
            throw new IllegalArgumentException("New reservation time cannot be in the past");
        }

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

        String timeToStr = timeTo.format(DateTimeFormatter.ofPattern("HH:mm"));

        RestaurantTable table = tableRepository.findById(existing.tableId)
                .orElseThrow(() -> new ItemNotFoundException("Table not found"));

        String locationAddress = locationRepository.getLocationAddressById(table.locationId);

        if (fields instanceof UpdateReservationHandler.UpdateFieldsWaiter waiterFields) {
            if (waiterFields.tableNumber() == null || waiterFields.locationId() == null) {
                throw new IllegalArgumentException("Table number and location id is required");
            }
            Integer newTableNumber = waiterFields.tableNumber();
            String newLocationId = waiterFields.locationId();

            locationAddress = locationRepository.getLocationAddressById(waiterFields.locationId());

            if (!newTableNumber.equals(table.tableNumber) || !table.locationId.equals(newLocationId)) {
                RestaurantTable newTable = tableRepository.findByLocationAndNumber(newLocationId, newTableNumber.toString())
                        .orElseThrow(() -> new ItemNotFoundException("New table not found for locationId: " + newLocationId + " and tableNumber: " + newTableNumber));

                if (newTable.capacity != null && guests > newTable.capacity) {
                    throw new IllegalArgumentException("New table capacity is not enough");
                }

                if (reservationRepository.hasConflictUpdate(reservationId, newTable.tableId, date, fields.timeFrom(), timeToStr)) {
                    throw new IllegalStateException("The new table is already booked for the selected time");
                }

                reservationRepository.update(reservationId, date, fields.timeFrom(), timeToStr, String.valueOf(guests),
                        newTable.tableId, newTable.locationId);

                return new UpdateReservationResponse(
                        reservationId,
                        locationAddress,
                        existing.customerId,
                        existing.waiterId,
                        newTable.tableId,
                        newTable.tableNumber,
                        newTable.locationId,
                        date,
                        fields.timeFrom() + "-" + timeToStr,
                        guests,
                        existing.status
                );
            }

            if (table.capacity != null && guests > table.capacity) {
                throw new IllegalArgumentException("Table capacity is not enough");
            }

            if (reservationRepository.hasConflictUpdate(reservationId, existing.tableId, date, fields.timeFrom(), timeToStr)) {
                throw new IllegalStateException("This table is already booked for the selected time");
            }

            reservationRepository.update(reservationId, date, fields.timeFrom(), timeToStr, String.valueOf(guests),
                    existing.tableId, existing.locationId);


            return new UpdateReservationResponse(
                    reservationId,
                    locationAddress,
                    existing.customerId,
                    existing.waiterId,
                    existing.tableId,
                    table.tableNumber,
                    existing.locationId,
                    date,
                    fields.timeFrom() + "-" + timeToStr,
                    guests,
                    existing.status
            );
        }

        if (table.capacity != null && guests > table.capacity) {
            throw new IllegalArgumentException("Table capacity is not enough");
        }

        if (reservationRepository.hasConflictUpdate(reservationId, existing.tableId, date, fields.timeFrom(), timeToStr)) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        reservationRepository.update(reservationId, date, fields.timeFrom(), timeToStr, String.valueOf(guests));

        return new UpdateReservationResponse(
                reservationId,
                locationAddress,
                existing.customerId,
                existing.waiterId,
                existing.tableId,
                table.tableNumber,
                table.locationId,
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

        validateAccess(callerEmail, reservation);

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

    private Reservation createReservation(String userId,
                                          UserRole userRole,
                                          RestaurantTable table,
                                          boolean isAnonymous,
                                          ReservationClientRequest req) {
        return new Reservation(
                UUID.randomUUID().toString(),
                userId,
                table.waiterId,
                table.tableId,
                table.locationId,
                Integer.parseInt(req.guestsNumber),
                req.date + "T" + req.timeFrom + ":00Z",
                req.date + "T" + req.timeTo + ":00Z",
                ReservationStatus.RESERVED,
                isAnonymous,
                userRole,
                DynamoDbMapper.now()
        );
    }

    private CreateReservationResponse createReservationResponse(String reservationId, String customerId, Reservation reservation, ReservationClientRequest req) {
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

    private RestaurantTable validateAndGetTableForReservation(
            String locationId, String tableNumber, String guestsNumber,
            String date, String timeFrom, String timeTo) throws ItemNotFoundException {

        if (locationId == null || tableNumber == null || guestsNumber == null ||
                date == null || timeFrom == null || timeTo == null) {
            throw new IllegalArgumentException("Missing required fields in reservation request");
        }

        // 1. Validate numbers
        int parsedGuests;
        try {
            parsedGuests = Integer.parseInt(guestsNumber);
            if (parsedGuests <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Guests count must be a valid positive number.");
        }
        try {
            Integer.parseInt(tableNumber);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("tableNumber must be a valid number");
        }

        // 2. Validate dates
        if (!DateUtils.isValidDateTimeFormat(date, timeFrom, timeTo)) {
            throw new IllegalArgumentException("Invalid date or time format. Expected YYYY-MM-DD and HH:mm");
        }
        if (DateUtils.isDateInPast(date, timeFrom)) {
            throw new IllegalArgumentException("Reservation time cannot be in the past");
        }
        if (!DateUtils.isTimeRangeValid(timeFrom, timeTo)) {
            throw new IllegalArgumentException("Invalid time slot");
        }

        // 3. Find Table and Check Capacity
        RestaurantTable table = tableRepository.findByLocationAndNumber(locationId, tableNumber)
                .orElseThrow(() -> new ItemNotFoundException("Table not found for locationId: " + locationId + " and tableNumber: " + tableNumber));

        if (table.capacity != null && parsedGuests > table.capacity) {
            throw new IllegalArgumentException("Table capacity is not enough for " + parsedGuests + " guests");
        }

        // 4. Check Conflicts
        if (reservationRepository.hasConflictCreation(table.tableId, date, timeFrom, timeTo)) {
            throw new IllegalStateException("This table is already booked for the selected time");
        }

        return table; // Return the validated table so the caller can use it!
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

    private void validateAccess(String callerId, Reservation reservation) throws AccessDeniedException {
        boolean isCustomer = callerId.equals(reservation.customerId);

        if (!isCustomer) {
            String staffLocationId = staffRepository.getLocationIdByEmail(callerId);

            if (staffLocationId == null) {
                throw new AccessDeniedException("Access denied");
            }

            if (!staffLocationId.equals(reservation.locationId)) {
                throw new AccessDeniedException("You are not allowed to modify reservations for this location");
            }
        }
    }
}