package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.reservations.UpdateReservationHandler;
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
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private TableRepository tableRepository;
    @Mock
    private FeedbackRepository feedbackRepository;
    @Mock
    private LocationRepository locationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StaffRepository staffRepository;

    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(
                reservationRepository, tableRepository, feedbackRepository,
                locationRepository, userRepository, staffRepository
        );
    }

    @Test
    @DisplayName("Should successfully fetch and map reservation details for customer")
    void getReservationsShouldReturnDetails() throws ItemNotFoundException {
        String email = "customer@test.com";
        Reservation res = new Reservation();
        res.reservationId = "res-1";
        res.tableId = "table-1";
        res.locationId = "loc-1";
        res.startTime = "2026-04-01T18:00:00Z";
        res.endTime = "2026-04-01T20:00:00Z";
        res.createdBy = UserRole.CUSTOMER;
        res.customerId = "cust-1";

        RestaurantTable table = new RestaurantTable("table-1", "loc-1", 4, 5, "waiter-1");

        User user = new User("cust-1", "customer@test.com", UserRole.CUSTOMER, "John", "Doe", null, null, null);

        List<Reservation> mutableList = new ArrayList<>(List.of(res));

        when(reservationRepository.findByCustomerId(eq(email))).thenReturn(mutableList);
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(table));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("123 Main St");
        when(userRepository.findById("cust-1")).thenReturn(Optional.of(user));

        List<ReservationDetailResponse> results = reservationService.getReservations(email, UserRole.CUSTOMER, null);

        assertFalse(results.isEmpty());
        ReservationDetailResponse detail = results.get(0);
        assertEquals("John Doe", detail.clientName());
        assertEquals(5, detail.tableNumber());
        assertEquals("123 Main St", detail.locationAddress());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException for roles other than CUSTOMER or WAITER")
    void getReservationsShouldFailForAdminRole() {
        String email = "admin@restaurant.com";
        UserRole unsupportedRole = UserRole.ADMIN;
        ReservationsQuery query = new ReservationsQuery(null, null, null);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                reservationService.getReservations(email, unsupportedRole, query)
        );

        assertEquals("Only searching for roles CUSTOMER and WAITER is supported.", exception.getMessage());
        verifyNoInteractions(reservationRepository);
    }

    @Test
    @DisplayName("Should create reservation successfully when inputs are valid")
    void createReservationByCustomerShouldSucceed() throws ItemNotFoundException {
        ReservationClientRequest req = new ReservationClientRequest();
        req.locationId = "loc-1";
        req.tableNumber = "10";
        req.guestsNumber = "2";
        req.date = "2026-12-01";
        req.timeFrom = "18:00";
        req.timeTo = "19:30";

        RestaurantTable table = new RestaurantTable("table-10", "loc-1", 4, 10, "waiter-1");

        when(tableRepository.findByLocationAndNumber("loc-1", "10")).thenReturn(Optional.of(table));

        when(reservationRepository.hasConflictCreation("table-10", "2026-12-01", "18:00", "19:30"))
                .thenReturn(false);

        CreateReservationResponse response = reservationService.createReservationByCustomer("cust-123", req);

        assertNotNull(response);
        assertEquals(2, response.guests());
        assertEquals(ReservationStatus.RESERVED, response.status());
        assertEquals("18:00-19:30", response.time());

        verify(reservationRepository).save(any(Reservation.class));
    }

    @Test
    @DisplayName("Should throw AccessDeniedException if staff modifies reservation at wrong location")
    void validateAccessShouldFailForWrongLocationStaff() {
        String staffEmail = "waiter@loc2.com";
        Reservation res = new Reservation();
        res.locationId = "loc-1";
        res.customerId = "different-customer";

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));
        when(staffRepository.getLocationIdByEmail(staffEmail)).thenReturn("loc-2");

        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);

        assertThrows(AccessDeniedException.class, () ->
                reservationService.updateReservation("res-1", staffEmail, fields));
    }

    @Test
    @DisplayName("Should handle table not found in repository")
    void getReservationsShouldThrowExceptionIfTableMissing() {
        Reservation res = new Reservation();
        res.tableId = "missing-table";

        List<Reservation> mutableList = new java.util.ArrayList<>(List.of(res));

        when(reservationRepository.findByCustomerId(anyString())).thenReturn(mutableList);
        when(tableRepository.findById("missing-table")).thenReturn(Optional.empty());

        assertThrows(ItemNotFoundException.class, () ->
                reservationService.getReservations("test@test.com", UserRole.CUSTOMER, null));
    }

    // --- createReservationByWaiter ---

    @Test
    @DisplayName("Should create reservation for waiter (anonymous) successfully")
    void createReservationByWaiterShouldSucceedForAnonymous() throws ItemNotFoundException, AccessDeniedException {
        ReservationWaiterRequest req = new ReservationWaiterRequest();
        req.locationId = "loc-1";
        req.tableNumber = "5";
        req.guestsNumber = "4";
        req.date = "2026-12-01";
        req.timeFrom = "18:00";
        req.timeTo = "19:30";
        req.clientType = ClientType.WAITER; // triggers isWaiter = true

        RestaurantTable table = new RestaurantTable("t-5", "loc-1", 4, 5, "w-1");
        when(tableRepository.findByLocationAndNumber("loc-1", "5")).thenReturn(Optional.of(table));
        when(reservationRepository.hasConflictCreation(any(), any(), any(), any())).thenReturn(false);

        CreateReservationResponse response = reservationService.createReservationByWaiter(req);

        assertNotNull(response);
        assertEquals(UserRole.WAITER.name(), response.customerId());
        verify(reservationRepository).save(any(Reservation.class));
    }

    @Test
    @DisplayName("Should throw exception when clientType is missing for waiter request")
    void createReservationByWaiterShouldFailWithoutClientType() {
        ReservationWaiterRequest req = new ReservationWaiterRequest();
        assertThrows(IllegalArgumentException.class, () -> reservationService.createReservationByWaiter(req));
    }

    // --- updateReservation ---

    @Test
    @DisplayName("Should allow customer to update their own reservation if details are valid")
    void updateReservationShouldSucceedForCustomer() throws ItemNotFoundException, AccessDeniedException {
        String resId = "res-1";
        String callerId = "cust-1";

        Reservation existing = new Reservation();
        existing.reservationId = resId;
        existing.customerId = callerId;
        existing.status = ReservationStatus.RESERVED;
        existing.tableId = "t-10";
        existing.startTime = "2026-12-01T18:00:00Z";

        RestaurantTable table = new RestaurantTable("t-10", "loc-1", 4, 10, "w-1");
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);
        when(fields.timeFrom()).thenReturn("18:00");
        when(fields.timeTo()).thenReturn("19:30");
        when(fields.guestsNumber()).thenReturn("2");

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(existing));
        when(tableRepository.findById("t-10")).thenReturn(Optional.of(table));
        when(reservationRepository.hasConflictUpdate(any(), any(), any(), any(), any())).thenReturn(false);

        UpdateReservationResponse response = reservationService.updateReservation(resId, callerId, fields);

        assertNotNull(response);
        assertEquals(2, response.guests());
        verify(reservationRepository).update(eq(resId), any(), any(), any(), eq("2"));
    }

    @Test
    @DisplayName("Should fail update if reservation status is not RESERVED")
    void updateReservationShouldFailIfFinished() {
        String resId = "res-1";
        String ownerId = "owner-123";

        Reservation completed = new Reservation();
        completed.reservationId = resId;
        completed.status = ReservationStatus.FINISHED;
        completed.customerId = ownerId;

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(completed));

        assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation(resId, ownerId, mock(UpdateReservationHandler.UpdateFields.class)));
    }

    @Test
    @DisplayName("Should throw exception if capacity is exceeded during update")
    void updateReservationShouldFailOnCapacity() {
        Reservation existing = new Reservation();
        existing.customerId = "c1";
        existing.status = ReservationStatus.RESERVED;
        existing.tableId = "t-1";
        existing.startTime = "2026-12-01T18:00:00Z";

        RestaurantTable table = new RestaurantTable("t-1", "loc-1", 2, 1, "w-1");
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);
        when(fields.guestsNumber()).thenReturn("10"); // 10 guests for table of 2
        when(fields.timeFrom()).thenReturn("18:00");
        when(fields.timeTo()).thenReturn("19:30");

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(tableRepository.findById("t-1")).thenReturn(Optional.of(table));

        assertThrows(IllegalArgumentException.class, () -> reservationService.updateReservation("res-1", "c1", fields));
    }

    // --- Update Field Validations ---

    @Test
    @DisplayName("Should throw exception when update fields are null")
    void updateReservationShouldFailForNullFields() {
        assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "user-1", null));
    }

    @Test
    @DisplayName("Should throw exception when specific required update fields are null")
    void updateReservationShouldFailForNullRequiredFields() {
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);
        when(fields.timeFrom()).thenReturn(null);

        Reservation res = createValidReservation("res-1", "user-1", ReservationStatus.RESERVED);
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "user-1", fields));
    }

    // --- Business Hours & Logic ---


    @ParameterizedTest
    @CsvSource({
            "08:00, Reservation start time cannot be before opening hours",
            "21:30, Reservation duration exceeds closing time"
    })
    @DisplayName("Should validate business hours and time logic")
    void updateReservationShouldEnforceBusinessHours(String start, String expectedMessage) {
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);

        // The specific field we are testing
        when(fields.timeFrom()).thenReturn(start);

        // Make these lenient since they are only used for the initial null-check
        lenient().when(fields.timeTo()).thenReturn("19:30");
        lenient().when(fields.guestsNumber()).thenReturn("2");
        // Removed fields.date() completely!

        Reservation res = createValidReservation("res-1", "user-1", ReservationStatus.RESERVED);
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        Exception ex = assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "user-1", fields));

        assertTrue(ex.getMessage().contains(expectedMessage),
                "Expected message to contain: " + expectedMessage + " but got: " + ex.getMessage());
    }

    // --- Waiter Specific Update Branches ---

    @Test
    @DisplayName("Should throw exception when waiter update fields missing table or location")
    void updateReservationWaiterShouldFailForMissingContext() {
        String resId = "res-1";
        String waiterEmail = "staff@test.com";

        UpdateReservationHandler.UpdateFieldsWaiter fields = mock(UpdateReservationHandler.UpdateFieldsWaiter.class);
        when(fields.timeFrom()).thenReturn("18:00");
        when(fields.timeTo()).thenReturn("19:30");
        when(fields.guestsNumber()).thenReturn("2");

        when(fields.tableNumber()).thenReturn(null);

        Reservation res = createValidReservation(resId, "user-1", ReservationStatus.RESERVED);
        res.locationId = "loc-1";

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(res));
        when(staffRepository.getLocationIdByEmail(waiterEmail)).thenReturn("loc-1");
        when(tableRepository.findById(res.tableId))
                .thenReturn(Optional.of(new RestaurantTable(res.tableId, "loc-1", 4, 1, "w1")));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation(resId, waiterEmail, fields));

        assertEquals("Table number and location id is required", ex.getMessage());
    }

    @Test
    @DisplayName("Should throw IllegalStateException if new table is already booked (Waiter move)")
    void updateReservationWaiterShouldFailOnConflict() {
        UpdateReservationHandler.UpdateFieldsWaiter fields = mock(UpdateReservationHandler.UpdateFieldsWaiter.class);
        when(fields.tableNumber()).thenReturn(50);
        when(fields.locationId()).thenReturn("loc-1");
        when(fields.timeFrom()).thenReturn("18:00");

        when(fields.timeTo()).thenReturn("19:30");

        when(fields.guestsNumber()).thenReturn("2");

        Reservation existing = createValidReservation("res-1", "user-1", ReservationStatus.RESERVED);
        existing.tableId = "old-t";
        existing.locationId = "loc-1";

        RestaurantTable oldTable = new RestaurantTable("old-t", "loc-1", 4, 1, "w1");
        RestaurantTable newTable = new RestaurantTable("new-t", "loc-1", 4, 50, "w1");

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(tableRepository.findById("old-t")).thenReturn(Optional.of(oldTable));
        when(tableRepository.findByLocationAndNumber("loc-1", "50")).thenReturn(Optional.of(newTable));
        when(staffRepository.getLocationIdByEmail(any())).thenReturn("loc-1");

        when(reservationRepository.hasConflictUpdate(any(), any(), any(), any(), any())).thenReturn(true);

        assertThrows(IllegalStateException.class, () ->
                reservationService.updateReservation("res-1", "staff@test.com", fields));
    }

    // --- Helper & Catch Blocks ---

    @Test
    @DisplayName("Should handle malformed time strings in catch block")
    void parseTimeShouldThrowExceptionOnInvalidFormat() {
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);

        // The invalid time we are testing
        when(fields.timeFrom()).thenReturn("invalid-time");

        // Use lenient() for the other fields just in case they are checked during null validation
        lenient().when(fields.timeTo()).thenReturn("19:30");
        lenient().when(fields.guestsNumber()).thenReturn("2");
        // We completely removed the fields.date() stub because the service no longer calls it!

        Reservation res = createValidReservation("res-1", "u1", ReservationStatus.RESERVED);
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        // The service catches DateTimeParseException and throws IllegalArgumentException
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "u1", fields));

        // Bonus: verify the specific error message matches your catch block!
        assertTrue(ex.getMessage().contains("timeFrom must be in a valid HH:mm format"));
    }

    @Test
    @DisplayName("Should throw AccessDeniedException when staff location is not found")
    void validateAccessShouldFailWhenStaffHasNoLocation() {
        Reservation res = new Reservation();
        res.reservationId = "res-1";
        res.customerId = "owner-id";
        res.locationId = "loc-1";

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        when(staffRepository.getLocationIdByEmail("stranger@test.com")).thenReturn(null);

        assertThrows(AccessDeniedException.class, () ->
                reservationService.cancelReservation("res-1", "stranger@test.com"));
    }

    // --- cancelReservation ---

    @Test
    @DisplayName("Should fail cancellation if current time is less than 30 mins before start")
    void cancelReservationShouldFailIfTooLate() {
        String resId = "res-1";
        String caller = "cust-1";
        String verySoon = LocalDateTime.now().plusMinutes(10).format(DateTimeFormatter.ISO_DATE_TIME);

        Reservation existing = new Reservation();
        existing.reservationId = resId;
        existing.customerId = caller;
        existing.status = ReservationStatus.RESERVED;
        existing.startTime = verySoon;

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () -> reservationService.cancelReservation(resId, caller));
    }

    @Test
    @DisplayName("Should fail cancellation if reservation is already cancelled")
    void cancelReservationShouldFailIfAlreadyCancelled() {
        String resId = "res-1";
        String ownerEmail = "owner@test.com";

        Reservation cancelled = new Reservation();
        cancelled.reservationId = resId;
        cancelled.status = ReservationStatus.CANCELED;
        cancelled.customerId = ownerEmail;

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(cancelled));

        assertThrows(IllegalStateException.class, () ->
                reservationService.cancelReservation(resId, ownerEmail));
    }

    // --- validateAndGetTableForReservation ---

    @Test
    @DisplayName("Should throw IllegalArgumentException if reservation time is in the past")
    void validateTableShouldFailForPastDate() {
        assertThrows(IllegalArgumentException.class, () ->
                reservationService.createReservationByCustomer("c1", createRequest("2020-01-01", "10:00", "11:30")));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException for invalid guests number format")
    void validateTableShouldFailForBadGuestFormat() {
        ReservationClientRequest req = createRequest("2026-12-01", "18:00", "19:30");
        req.guestsNumber = "not-a-number";

        assertThrows(IllegalArgumentException.class, () -> reservationService.createReservationByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should fail if table capacity is smaller than requested guests")
    void validateTableShouldFailForCapacity() {
        ReservationClientRequest req = createRequest("2026-12-01", "18:00", "19:30");
        req.guestsNumber = "10";

        RestaurantTable smallTable = new RestaurantTable("t-1", "loc-1", 2, 1, "w-1");
        when(tableRepository.findByLocationAndNumber(any(), any())).thenReturn(Optional.of(smallTable));

        assertThrows(IllegalArgumentException.class, () -> reservationService.createReservationByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should fail waiter update if new table capacity is insufficient (Line 217)")
    void updateReservationWaiterShouldFailForNewTableCapacity() {
        UpdateReservationHandler.UpdateFieldsWaiter fields = createWaiterFields("10", "loc-1", 50);
        Reservation existing = createValidReservation("res-1", "u1", ReservationStatus.RESERVED);

        RestaurantTable oldTable = new RestaurantTable("old-t", "loc-1", 4, 1, "w1");
        RestaurantTable newSmallTable = new RestaurantTable("new-t", "loc-1", 5, 50, "w1"); // Cap is 5, but we requested 10

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(tableRepository.findById(any())).thenReturn(Optional.of(oldTable));
        when(staffRepository.getLocationIdByEmail(any())).thenReturn("loc-1");
        when(tableRepository.findByLocationAndNumber("loc-1", "50")).thenReturn(Optional.of(newSmallTable));

        assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "waiter@test.com", fields));
    }

    @Test
    @DisplayName("Should fail waiter update if same table exceeds capacity (Line 246)")
    void updateReservationWaiterShouldFailForSameTableCapacity() {
        // Table number remains 1, but guests changed to 10
        UpdateReservationHandler.UpdateFieldsWaiter fields = createWaiterFields("10", "loc-1", 1);
        Reservation existing = createValidReservation("res-1", "u1", ReservationStatus.RESERVED);

        RestaurantTable table = new RestaurantTable("t1", "loc-1", 5, 1, "w1");

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(tableRepository.findById(any())).thenReturn(Optional.of(table));
        when(staffRepository.getLocationIdByEmail(any())).thenReturn("loc-1");

        assertThrows(IllegalArgumentException.class, () ->
                reservationService.updateReservation("res-1", "waiter@test.com", fields));
    }


    @Test
    @DisplayName("Should fail standard update if table is already booked (Line 303)")
    void updateReservationShouldFailOnConflict() {
        UpdateReservationHandler.UpdateFields fields = createStandardFields("2", "2026-12-01", "18:00");
        Reservation existing = createValidReservation("res-1", "u1", ReservationStatus.RESERVED);

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(tableRepository.findById(any())).thenReturn(Optional.of(new RestaurantTable("t1", "loc-1", 4, 1, "w1")));
        when(reservationRepository.hasConflictUpdate(any(), any(), any(), any(), any())).thenReturn(true);

        assertThrows(IllegalStateException.class, () ->
                reservationService.updateReservation("res-1", "u1", fields));
    }


    @Test
    @DisplayName("Should fail cancellation if status is not RESERVED (Line 344)")
    void cancelReservationShouldFailIfStatusInvalid() {
        Reservation completed = createValidReservation("res-1", "u1", ReservationStatus.FINISHED);
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(completed));

        assertThrows(IllegalStateException.class, () ->
                reservationService.cancelReservation("res-1", "u1"));
    }


    @Test
    @DisplayName("Should fail if required creation fields are missing (Line 400)")
    void validateTableShouldFailForMissingFields() {
        ReservationClientRequest req = new ReservationClientRequest(); // All null
        assertThrows(IllegalArgumentException.class, () ->
                reservationService.createReservationByCustomer("u1", req));
    }

    @Test
    @DisplayName("Should fail if tableNumber is non-numeric (Line 414)")
    void validateTableShouldFailForNonNumericTable() {
        ReservationClientRequest req = createFullRequest("2026-12-01", "18:00", "19:30");
        req.tableNumber = "NAN";
        assertThrows(IllegalArgumentException.class, () ->
                reservationService.createReservationByCustomer("u1", req));
    }

    @Test
    @DisplayName("Should fail if time slot is invalid (Line 425)")
    void validateTableShouldFailForInvalidTimeSlot() {
        ReservationClientRequest req = createFullRequest("2026-12-01", "20:00", "18:00"); // End before start
        assertThrows(IllegalArgumentException.class, () ->
                reservationService.createReservationByCustomer("u1", req));
    }

    @Test
    @DisplayName("Should fail if table is already booked during creation (Line 438)")
    void validateTableShouldFailOnConflict() {
        ReservationClientRequest req = createFullRequest("2026-12-01", "18:00", "19:30");
        when(tableRepository.findByLocationAndNumber(any(), any())).thenReturn(Optional.of(new RestaurantTable("t1", "loc-1", 4, 1, "w1")));
        when(reservationRepository.hasConflictCreation(any(), any(), any(), any())).thenReturn(true);

        assertThrows(IllegalStateException.class, () ->
                reservationService.createReservationByCustomer("u1", req));
    }

    // --- Helpers ---

    private ReservationClientRequest createRequest(String date, String from, String to) {
        ReservationClientRequest req = new ReservationClientRequest();
        req.locationId = "loc-1";
        req.tableNumber = "1";
        req.guestsNumber = "2";
        req.date = date;
        req.timeFrom = from;
        req.timeTo = to;
        return req;
    }

    private Reservation createValidReservation(String id, String owner, ReservationStatus status) {
        Reservation res = new Reservation();
        res.reservationId = id;
        res.customerId = owner;
        res.status = status;
        res.locationId = "loc-1";
        res.tableId = "t-1";
        res.startTime = "2026-12-31T18:00:00";
        res.guestsCount = 2;
        return res;
    }

    private UpdateReservationHandler.UpdateFieldsWaiter createWaiterFields(String guests, String locId, Integer tableNum) {
        UpdateReservationHandler.UpdateFieldsWaiter fields = mock(UpdateReservationHandler.UpdateFieldsWaiter.class);

        // Use lenient() for shared mock setups
        lenient().when(fields.guestsNumber()).thenReturn(guests);
        lenient().when(fields.locationId()).thenReturn(locId);
        lenient().when(fields.tableNumber()).thenReturn(tableNum);
        lenient().when(fields.date()).thenReturn("2026-12-01");
        lenient().when(fields.timeFrom()).thenReturn("18:00");
        lenient().when(fields.timeTo()).thenReturn("19:30");

        return fields;
    }

    private UpdateReservationHandler.UpdateFields createStandardFields(String guests, String date, String time) {
        UpdateReservationHandler.UpdateFields fields = mock(UpdateReservationHandler.UpdateFields.class);

        // Use lenient() for shared mock setups
        lenient().when(fields.guestsNumber()).thenReturn(guests);
        lenient().when(fields.date()).thenReturn(date);
        lenient().when(fields.timeFrom()).thenReturn(time);
        lenient().when(fields.timeTo()).thenReturn("19:30");

        return fields;
    }

    private ReservationClientRequest createFullRequest(String date, String from, String to) {
        ReservationClientRequest req = new ReservationClientRequest();
        req.locationId = "loc-1";
        req.tableNumber = "1";
        req.guestsNumber = "2";
        req.date = date;
        req.timeFrom = from;
        req.timeTo = to;
        return req;
    }
}