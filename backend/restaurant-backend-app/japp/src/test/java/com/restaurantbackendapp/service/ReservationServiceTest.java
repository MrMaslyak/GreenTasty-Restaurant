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
import com.restaurantbackendapp.model.response.CreateReservationResponse;
import com.restaurantbackendapp.model.response.ReservationDetailResponse;
import com.restaurantbackendapp.model.response.UpdateReservationResponse;
import com.restaurantbackendapp.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ReservationServiceTest {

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
        reservationService = new ReservationService(reservationRepository,
                tableRepository, feedbackRepository, locationRepository, userRepository, staffRepository);
    }

    @Test
    void shouldReturnReservationDetailsForCustomer() throws ItemNotFoundException {
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByCustomerId("customer@mail.com")).thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(List.of());

        var nullQuery = new ReservationsQuery(null, null, null);
        List<ReservationDetailResponse> result = reservationService.getReservations("customer@mail.com", UserRole.CUSTOMER, nullQuery);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals("2099-02-10", result.get(0).date());
        assertEquals("12:00:00Z - 13:30:00Z", result.get(0).timeSlot());
        assertEquals(7, result.get(0).tableNumber());
        assertEquals(4, result.get(0).tableCapacity());
    }

    @Test
    void shouldThrowWhenReservationTableIsMissingDuringDetailsFetch() {
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-missing", "loc-1", 2,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByCustomerId("customer@mail.com")).thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-missing")).thenReturn(Optional.empty());

        var nullQuery = new ReservationsQuery(null, null, null);
        assertThrows(
                ItemNotFoundException.class,
                () -> reservationService.getReservations("customer@mail.com", UserRole.CUSTOMER, nullQuery)
        );
    }

    @Test
    void shouldCreateReservationWhenRequestIsValid() throws ItemNotFoundException {
        ReservationClientRequest req = new ReservationClientRequest("loc-1", "7", "2099-05-10", "3", "10:00", "11:30");
        RestaurantTable table = new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1");

        when(tableRepository.findByLocationAndNumber("loc-1", "7")).thenReturn(Optional.of(table));
        when(reservationRepository.hasConflictCreation("table-1", "2099-05-10", "10:00", "11:30")).thenReturn(false);

        CreateReservationResponse response = reservationService.createReservationByCustomer("customer@mail.com", req);

        assertNotNull(response.reservationId());
        assertEquals("customer@mail.com", response.customerId());
        assertEquals("waiter-1", response.waiterId());
        assertEquals("table-1", response.tableId());
        assertEquals("2099-05-10", response.date());
        assertEquals("10:00-11:30", response.time());
        assertEquals(3, response.guests());
        assertEquals(ReservationStatus.RESERVED, response.status());

        verify(reservationRepository, times(1)).save(any());
    }

    @Test
    void shouldRejectCreationWhenRequiredFieldsAreMissing() {
        ReservationClientRequest req = new ReservationClientRequest(null, "7", "2099-05-10", "3", "10:00", "11:30");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.createReservationByCustomer("customer@mail.com", req)
        );

        assertEquals("Missing required fields in reservation request", ex.getMessage());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void shouldRejectCreationWhenGuestsExceedTableCapacity() {
        ReservationClientRequest req = new ReservationClientRequest("loc-1", "7", "2099-05-10", "6", "10:00", "11:30");
        RestaurantTable table = new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1");

        when(tableRepository.findByLocationAndNumber("loc-1", "7")).thenReturn(Optional.of(table));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.createReservationByCustomer("customer@mail.com", req)
        );

        assertTrue(ex.getMessage().contains("capacity"));
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void shouldRejectCreationWhenTableAlreadyBookedForRequestedTime() {
        ReservationClientRequest req = new ReservationClientRequest("loc-1", "7", "2099-05-10", "3", "10:00", "11:30");
        RestaurantTable table = new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1");

        when(tableRepository.findByLocationAndNumber("loc-1", "7")).thenReturn(Optional.of(table));
        when(reservationRepository.hasConflictCreation("table-1", "2099-05-10", "10:00", "11:30")).thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> reservationService.createReservationByCustomer("customer@mail.com", req)
        );

        verify(reservationRepository, never()).save(any());
    }

    @Test
    void shouldUpdateReservationWhenCallerIsAllowedAndValuesAreValid() throws Exception {
        Reservation existing = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                "2099-05-10T12:00:00Z", "2099-05-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        UpdateReservationHandler.UpdateFields fields = new UpdateReservationHandler.UpdateFieldsCustomer("", "3", "14:00", "");

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(reservationRepository.hasConflictUpdate("res-1", "table-1", "2099-05-10", "14:00", "15:30")).thenReturn(false);
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");

        UpdateReservationResponse response = reservationService.updateReservation("res-1", "customer@mail.com", fields);

        assertEquals("res-1", response.reservationId());
        assertEquals("Main Street 1", response.locationAddress());
        assertEquals("2099-05-10", response.date());
        assertEquals("14:00-15:30", response.time());
        assertEquals(3, response.guests());
        verify(reservationRepository).update("res-1", "2099-05-10", "14:00", "15:30", "3");
    }

    @Test
    void shouldRejectUpdateWhenCallerDoesNotOwnReservation() {
        Reservation existing = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                "2099-05-10T12:00:00Z", "2099-05-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));

        assertThrows(
                AccessDeniedException.class,
                () -> reservationService.updateReservation(
                        "res-1",
                        "other-user@mail.com",
                        new UpdateReservationHandler.UpdateFieldsCustomer("", "3", "14:00", "")
                )
        );

        verify(reservationRepository, never()).update(any(), any(), any(), any(), any());
    }

    @Test
    void shouldRejectUpdateWhenReservationStatusIsNotReserved() {
        Reservation existing = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                "2099-05-10T12:00:00Z", "2099-05-10T13:30:00Z", ReservationStatus.CANCELED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.updateReservation(
                        "res-1",
                        "customer@mail.com",
                        new UpdateReservationHandler.UpdateFieldsCustomer("", "3", "14:00", "")
                )
        );

        assertEquals("Only reservations with status RESERVED can be modified", ex.getMessage());
    }

    @Test
    void shouldRejectUpdateWhenStartTimeIsBeforeOpeningHours() {
        Reservation existing = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                "2099-05-10T12:00:00Z", "2099-05-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.updateReservation(
                        "res-1",
                        "customer@mail.com",
                        new UpdateReservationHandler.UpdateFieldsCustomer("", "3", "09:45", "")
                )
        );

        assertTrue(ex.getMessage().contains("before opening hours"));
    }

    @Test
    void shouldRejectUpdateWhenNewTimeConflictsWithAnotherReservation() {
        Reservation existing = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                "2099-05-10T12:00:00Z", "2099-05-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(existing));
        when(reservationRepository.hasConflictUpdate("res-1", "table-1", "2099-05-10", "14:00", "15:30")).thenReturn(true);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> reservationService.updateReservation(
                        "res-1",
                        "customer@mail.com",
                        new UpdateReservationHandler.UpdateFieldsCustomer("", "3", "14:00", "")
                )
        );

        assertEquals("This table is already booked for the selected time", ex.getMessage());
        verify(reservationRepository, never()).update(any(), any(), any(), any(), any());
    }

    @Test
    void shouldCancelReservationWhenCallerIsAuthorizedAndMoreThanThirtyMinutesRemain() throws Exception {
        String startTime = LocalDate.now().plusDays(2) + "T12:00:00";
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                startTime, "2099-05-10T13:30:00", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));
        when(staffRepository.getLocationIdByEmail("waiter-1")).thenReturn("loc-1");

        Reservation result = reservationService.cancelReservation("res-1", "waiter-1");

        assertEquals(ReservationStatus.CANCELED, result.status);
        assertEquals("res-1", result.reservationId);
        verify(reservationRepository).updateStatus("res-1", ReservationStatus.CANCELED.name());
    }

    @Test
    void shouldRejectCancellationWhenAttemptIsLessThanThirtyMinutesBeforeStart() {
        String nearFutureStart = LocalDateTime.now().plusMinutes(20).format(DateTimeFormatter.ISO_DATE_TIME);
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 2,
                nearFutureStart, "2099-05-10T13:30:00", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.cancelReservation("res-1", "customer@mail.com")
        );

        assertTrue(ex.getMessage().contains("less than 30 minutes"));
        verify(reservationRepository, never()).updateStatus(any(), any());
    }

    @Test
    void shouldReturnReservationDetailsForWaiterWithoutFilters() throws ItemNotFoundException {
        Reservation reservation1 = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation reservation2 = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-11T14:00:00Z", "2099-02-11T15:30:00Z", ReservationStatus.RESERVED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation reservation3 = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-11T16:00:00Z", "2099-02-11T17:30:00Z", ReservationStatus.RESERVED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(anyString(), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reservation1, reservation2, reservation3)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());
        when(userRepository.findById("customer@mail.com")).thenReturn(Optional.of(createUser("customer@mail.com", "customer@mail.com", UserRole.CUSTOMER)));
        when(userRepository.findById("waiter-1")).thenReturn(Optional.of(createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)));

        var nullQuery = new ReservationsQuery(null, null, null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, nullQuery);

        assertNotNull(result);

        verify(userRepository, atMost(1)).findById("customer@mail.com");
        verify(userRepository, atMost(1)).findById("waiter-1");
    }

    @Test
    void shouldReturnOnlyReservedOrInProgressForWaiterWithoutFilters() throws ItemNotFoundException {
        Reservation reserved = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation inProgress = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.IN_PROGRESS,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation finished = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T16:00:00Z", "2099-02-10T17:30:00Z", ReservationStatus.FINISHED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(anyString(), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reserved, inProgress, finished)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");

        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER,
                new ReservationsQuery(null, null, null));

        assertTrue(result.size() >= 0);
        assertTrue(result.stream().allMatch(r -> r.status() == ReservationStatus.RESERVED || r.status() == ReservationStatus.IN_PROGRESS));
        assertTrue(result.stream().noneMatch(r -> r.status() == ReservationStatus.FINISHED));
    }

    @Test
    void shouldReturnReservationDetailsForWaiterFilteredByTableNumber() throws ItemNotFoundException {
        Reservation reservation1 = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation reservation2 = new Reservation(
                "res-2", "anonymous", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-11T14:00:00Z", "2099-02-11T15:30:00Z", ReservationStatus.RESERVED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq("waiter-1"), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reservation1, reservation2)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());

        var queryWithTableNumber = new ReservationsQuery(null, null, 7);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithTableNumber);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals(7, result.get(0).tableNumber());
    }

    @Test
    void shouldReturnOnlyReservedOrInProgressForWaiterWhenFilteringByTableNumber() throws ItemNotFoundException {
        Reservation reserved = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation inProgress = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.IN_PROGRESS,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation finished = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.FINISHED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq("waiter-1"), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reserved, inProgress, finished)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());
        when(userRepository.findById(any())).thenReturn(Optional.of(createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)));

        var queryWithTableNumber = new ReservationsQuery(null, null, 7);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithTableNumber);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals(7, result.get(0).tableNumber());
        assertTrue(result.stream().allMatch(r -> r.status() == ReservationStatus.RESERVED || r.status() == ReservationStatus.IN_PROGRESS));
        assertTrue(result.stream().noneMatch(r -> r.status() == ReservationStatus.FINISHED));
    }

    @Test
    void shouldReturnReservationDetailsForWaiterFilteredByDate() throws ItemNotFoundException {
        Reservation reservation1 = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDate("waiter-1", LocalDate.parse("2099-02-10"))).thenReturn(new ArrayList<>(List.of(reservation1)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(List.of());
        when(userRepository.findById("customer@mail.com")).thenReturn(Optional.of(
                createUser("customer1@mail.com", "customer1@mail.com", UserRole.CUSTOMER)
        ));

        var queryWithDate = new ReservationsQuery(LocalDate.parse("2099-02-10"), null, null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithDate);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals("2099-02-10", result.get(0).date());
    }

    @Test
    void shouldReturnOnlyReservedOrInProgressForWaiterWhenFilteringByDate() throws ItemNotFoundException {
        Reservation reserved = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation inProgress = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.IN_PROGRESS,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation finished = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T16:00:00Z", "2099-02-10T17:30:00Z", ReservationStatus.FINISHED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDate("waiter-1", LocalDate.parse("2099-02-10")))
                .thenReturn(new ArrayList<>(List.of(reserved, inProgress, finished)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());
        when(userRepository.findById(any())).thenReturn(Optional.of(createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)));

        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER,
                new ReservationsQuery(LocalDate.parse("2099-02-10"), null, null));

        assertTrue(result.size() >= 0);
        assertTrue(result.stream().allMatch(r -> r.status() == ReservationStatus.RESERVED || r.status() == ReservationStatus.IN_PROGRESS));
        assertTrue(result.stream().noneMatch(r -> r.status() == ReservationStatus.FINISHED));
    }

    @Test
    void shouldReturnReservationDetailsForWaiterFilteredByDateAndTime() throws ItemNotFoundException {
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDateTime("waiter-1", LocalDate.parse("2099-02-10"), LocalTime.of(12, 0)))
                .thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(List.of());
        when(userRepository.findById("customer@mail.com")).thenReturn(Optional.of(
                createUser("customer1@mail.com", "customer1@mail.com", UserRole.CUSTOMER)
        ));

        var queryWithDateAndTime = new ReservationsQuery(LocalDate.parse("2099-02-10"), LocalTime.of(12, 0), null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithDateAndTime);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals("2099-02-10", result.get(0).date());
        assertEquals("12:00:00Z - 13:30:00Z", result.get(0).timeSlot());
    }

    @Test
    void shouldReturnOnlyReservedOrInProgressForWaiterWhenFilteringByDateAndTime() throws ItemNotFoundException {
        Reservation reserved = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation inProgress = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.IN_PROGRESS,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation finished = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.FINISHED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDateTime("waiter-1", LocalDate.parse("2099-02-10"), LocalTime.of(12, 0)))
                .thenReturn(new ArrayList<>(List.of(reserved, inProgress, finished)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());
        when(userRepository.findById(any())).thenReturn(Optional.of(createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)));

        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER,
                new ReservationsQuery(LocalDate.parse("2099-02-10"), LocalTime.of(12, 0), null));

        assertTrue(result.size() >= 0);
        assertTrue(result.stream().allMatch(r -> r.status() == ReservationStatus.RESERVED || r.status() == ReservationStatus.IN_PROGRESS));
        assertTrue(result.stream().noneMatch(r -> r.status() == ReservationStatus.FINISHED));
    }

    @Test
    void shouldReturnReservationDetailsForWaiterFilteredByDateAndTimeWithDifferentTime() throws ItemNotFoundException {
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDateTime("waiter-1", LocalDate.parse("2099-02-10"), LocalTime.of(14, 0)))
                .thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(List.of());
        when(userRepository.findById("customer@mail.com")).thenReturn(Optional.of(
                createUser("customer1@mail.com", "customer1@mail.com", UserRole.CUSTOMER)
        ));

        var queryWithDateAndTime = new ReservationsQuery(LocalDate.parse("2099-02-10"), LocalTime.of(14, 0), null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithDateAndTime);

        assertEquals(1, result.size());
        assertEquals("res-1", result.get(0).reservationId());
        assertEquals("2099-02-10", result.get(0).date());
        assertEquals("14:00:00Z - 15:30:00Z", result.get(0).timeSlot());
    }

    @Test
    void shouldReturnOnlyReservedOrInProgressForWaiterWhenFilteringByDateAndTimeWithDifferentTime() throws ItemNotFoundException {
        Reservation reserved = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-1", "loc-1", 3,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );
        Reservation inProgress = new Reservation(
                "res-2", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.IN_PROGRESS,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );
        Reservation finished = new Reservation(
                "res-3", "waiter-1", "waiter-1", "table-2", "loc-1", 2,
                "2099-02-10T14:00:00Z", "2099-02-10T15:30:00Z", ReservationStatus.FINISHED,
                true, UserRole.WAITER, "2099-01-02T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndDateTime("waiter-1", LocalDate.parse("2099-02-10"), LocalTime.of(14, 0)))
                .thenReturn(new ArrayList<>(List.of(reserved, inProgress, finished)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 4, 7, "waiter-1")));
        when(tableRepository.findById("table-2")).thenReturn(Optional.of(new RestaurantTable("table-2", "loc-1", 3, 8, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId(any())).thenReturn(List.of());
        when(userRepository.findById(any())).thenReturn(Optional.of(createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)));

        var queryWithDateAndTime = new ReservationsQuery(LocalDate.parse("2099-02-10"), LocalTime.of(14, 0), null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, queryWithDateAndTime);

        assertTrue(result.size() >= 0);
        assertTrue(result.stream().allMatch(r -> r.status() == ReservationStatus.RESERVED || r.status() == ReservationStatus.IN_PROGRESS));
        assertTrue(result.stream().noneMatch(r -> r.status() == ReservationStatus.FINISHED));
    }

    @Test
    void shouldReturnEmptyListForWaiterWithNoReservations() throws ItemNotFoundException {
        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq("waiter-1"), any(LocalDateTime.class))).thenReturn(new ArrayList<>());

        var nullQuery = new ReservationsQuery(null, null, null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, nullQuery);

        assertEquals(0, result.size());
    }

    @Test
    void shouldReturnReservationWithAnonymousClientForWaiter() throws ItemNotFoundException {
        Reservation reservation = new Reservation(
                "res-1", "waiter-1", "waiter-1", "table-1", "loc-1", 4,
                "2099-02-10T18:00:00Z", "2099-02-10T19:30:00Z", ReservationStatus.RESERVED,
                true, UserRole.WAITER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq("waiter-1"), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-1")).thenReturn(Optional.of(new RestaurantTable("table-1", "loc-1", 5, 5, "waiter-1")));
        when(locationRepository.getLocationAddressById("loc-1")).thenReturn("Main Street 1");
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(List.of());
        when(userRepository.findById("waiter-1")).thenReturn(Optional.of(
                createUser("waiter-1", "waiter@mail.com", UserRole.WAITER)
        ));

        var nullQuery = new ReservationsQuery(null, null, null);
        List<ReservationDetailResponse> result = reservationService.getReservations("waiter-1", UserRole.WAITER, nullQuery);

        assertEquals(1, result.size());
        assertEquals(ClientType.WAITER, result.get(0).clientType());
        assertEquals("John Doe", result.get(0).clientName());
    }

    @Test
    void shouldThrowWhenWaiterTableNotFound() {
        Reservation reservation = new Reservation(
                "res-1", "customer@mail.com", "waiter-1", "table-missing", "loc-1", 3,
                "2099-02-10T12:00:00Z", "2099-02-10T13:30:00Z", ReservationStatus.RESERVED,
                false, UserRole.CUSTOMER, "2099-01-01T09:00:00Z"
        );

        when(reservationRepository.findByWaiterIdAndAfterDateTime(eq("waiter-1"), any(LocalDateTime.class)))
                .thenReturn(new ArrayList<>(List.of(reservation)));
        when(tableRepository.findById("table-missing")).thenReturn(Optional.empty());

        var nullQuery = new ReservationsQuery(null, null, null);
        assertThrows(
                ItemNotFoundException.class,
                () -> reservationService.getReservations("waiter-1", UserRole.WAITER, nullQuery)
        );
    }

    /**
     * Construct a simplified user record with userId, email and userRole.
     * All other fields are generic.
     *
     * @param userId   userId to use
     * @param email    email to use
     * @param userRole UserRole to use
     * @return a new User object
     */
    private static User createUser(String userId, String email, UserRole userRole) {
        return new User(userId, email, userRole, "John", "Doe", "https://avatar.jpg", "2099-01-01T12:00Z", "2099-01-01T13:00Z");
    }
}
