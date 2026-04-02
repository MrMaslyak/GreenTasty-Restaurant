package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.Location;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.FeedbackClientRequest;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.model.response.CreateFeedbackResponse;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    @Mock private FeedbackRepository feedbackRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private LocationRepository locationRepository;
    @Mock private UserRepository userRepository;

    private FeedbackService feedbackService;

    @BeforeEach
    void setUp() {
        feedbackService = new FeedbackService(
                feedbackRepository, reservationRepository, locationRepository, userRepository
        );
    }

    // --- GET FEEDBACKS (Pagination & Types) ---

    @Test
    @DisplayName("Should throw exception if feedback type is missing in query params")
    void getFeedbacksShouldFailForMissingType() {
        // 1. Use the correct Record type that the repository returns
        LocationResponse mockLocation = new LocationResponse(
                "loc-1",
                "123 Main St",
                "Description",
                50,
                0.5,
                "http://image.url",
                4.5
        );

        // 2. Now the types match, and 'thenReturn' will work
        when(locationRepository.getLocationById("loc-1")).thenReturn(mockLocation);

        Map<String, String> params = Collections.emptyMap();

        // Now it passes the ID check and throws the expected IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.getFeedbacks("loc-1", params, Collections.emptyList()));
    }

    @Test
    @DisplayName("Should return paged response for valid location and type")
    void getFeedbacksShouldReturnPagedResponse() throws ItemNotFoundException {
        // 1. Create the correct response record
        LocationResponse mockLocation = new LocationResponse(
                "loc-1", "123 Main St", "Desc", 50, 0.5, "url", 4.5
        );

        when(locationRepository.getLocationById("loc-1")).thenReturn(mockLocation);

        Map<String, String> params = Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "10");

        when(feedbackRepository.getFeedbacksByLocationIdIndex(anyString(), eq(FeedbackType.CUISINE_EXPERIENCE)))
                .thenReturn(Collections.emptyList());

        PageFeedbackListResponse response = feedbackService.getFeedbacks("loc-1", params, Collections.emptyList());

        assertNotNull(response);
        assertTrue(response.last());
        assertEquals(0, response.numberOfElements());
    }

    // --- UPDATE FEEDBACK ---

    @Test
    @DisplayName("Should throw AccessDeniedException when trying to update anonymous feedback")
    void updateFeedbackShouldFailForAnonymous() {
        Feedback anonFeedback = new Feedback("f1", "r1", "l1", null, FeedbackType.CUISINE_EXPERIENCE,
                5, "Good", "John", "Doe", true, true, "date", "");

        when(feedbackRepository.findById("f1")).thenReturn(Optional.of(anonFeedback));

        assertThrows(AccessDeniedException.class, () ->
                feedbackService.updateFeedback("f1", "user-1", new FeedbackUpdateRequest("new", 4)));
    }

    @Test
    @DisplayName("Should update rating at location for CUISINE_EXPERIENCE feedback")
    void updateFeedbackShouldUpdateLocationRating() throws ItemNotFoundException, AccessDeniedException {
        // Arrange
        Feedback existing = new Feedback("f1", "r1", "l1", null, FeedbackType.CUISINE_EXPERIENCE,
                3, "Old", "J", "D", false, true, "date", "");
        Reservation res = new Reservation();
        res.customerId = "user-1";
        res.locationId = "l1";

        when(feedbackRepository.findById("f1")).thenReturn(Optional.of(existing));
        when(reservationRepository.findById("r1")).thenReturn(Optional.of(res));
        LocalDateTime mockNow = LocalDateTime.now();
        when(feedbackRepository.update(anyString(), anyString(), anyInt())).thenReturn(mockNow);

        // Act
        feedbackService.updateFeedback("f1", "user-1", new FeedbackUpdateRequest("New Comment", 5));

        // Assert: Verify it specifically calls locationRepository for CUISINE
        verify(locationRepository).updateLocationRatingAfterUpdate("l1", 3, 5);
        verify(userRepository, never()).updateWaiterRatingAfterUpdate(any(), anyInt(), anyInt());
    }

    // --- CREATE FEEDBACK ---

    @Test
    @DisplayName("Should create feedback and update reservation status to FINISHED")
    void createFeedbackByCustomerShouldSucceed() {
        // Arrange
        String customerId = "cust-1";
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = 5;
        req.comment = "Amazing!";
        req.feedbackType = FeedbackType.SERVICE_QUALITY;

        Reservation res = new Reservation();
        res.reservationId = "res-1";
        res.status = ReservationStatus.SERVICE_PROVIDED;
        res.locationId = "loc-1";
        res.waiterId = "waiter-1"; // The service uses this ID

        User customer = new User(customerId, "email", UserRole.CUSTOMER, "John", "Doe", null, null, null);

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(Collections.emptyList());
        when(userRepository.findById(customerId)).thenReturn(Optional.of(customer));

        // Act
        CreateFeedbackResponse response = feedbackService.createFeedbackByCustomer(customerId, req);

        // Assert
        assertNotNull(response);
        assertEquals(5, response.rating());
        verify(reservationRepository).updateStatus("res-1", "FINISHED");

        // FIX: Changed "loc-1" to "waiter-1"
        verify(userRepository).updateWaiterRatingAfterCreate("waiter-1", 5);

        verify(feedbackRepository).save(any(Feedback.class));
    }

    @Test
    @DisplayName("Should throw IllegalStateException if feedback type already exists for reservation")
    void createFeedbackShouldFailIfDuplicateType() {
        // 1. Arrange: Provide ALL required fields for the request
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.feedbackType = FeedbackType.CUISINE_EXPERIENCE;
        req.rate = 5;            // Added to pass line 190
        req.comment = "Good";    // Added to pass line 196

        Reservation res = new Reservation();
        res.reservationId = "res-1";
        res.status = ReservationStatus.IN_PROGRESS;

        // Mock existing feedback of same type
        com.restaurantbackendapp.model.response.FeedbackInformation existing = mock(com.restaurantbackendapp.model.response.FeedbackInformation.class);
        when(existing.type()).thenReturn(FeedbackType.CUISINE_EXPERIENCE);

        // 2. Stubbing
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));
        when(feedbackRepository.getFeedbacksByReservationId("res-1")).thenReturn(java.util.List.of(existing));

        // 3. Act & Assert
        assertThrows(IllegalStateException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should throw ItemNotFoundException with specific message if reservation is missing (Line 100)")
    void updateFeedbackShouldFailIfReservationNotFound() {
        String feedbackId = "f-123";
        String resId = "res-999";
        Feedback existing = new Feedback(feedbackId, resId, "loc-1", null, FeedbackType.CUISINE_EXPERIENCE,
                5, "Msg", "F", "L", false, true, "date", "");

        when(feedbackRepository.findById(feedbackId)).thenReturn(Optional.of(existing));
        // Simulate missing reservation
        when(reservationRepository.findById(resId)).thenReturn(Optional.empty());

        ItemNotFoundException ex = assertThrows(ItemNotFoundException.class, () ->
                feedbackService.updateFeedback(feedbackId, "any-user", new FeedbackUpdateRequest("new", 4)));

        String expectedMsg = String.format("Reservation %s, referenced by feedback %s not found.", resId, feedbackId);
        assertEquals(expectedMsg, ex.getMessage());
    }

    @Test
    @DisplayName("Should throw AccessDeniedException if user is not the owner (Line 108)")
    void updateFeedbackShouldFailForWrongUser() {
        String feedbackId = "f-1";
        Feedback existing = new Feedback(feedbackId, "res-1", "loc-1", null, FeedbackType.CUISINE_EXPERIENCE,
                5, "Msg", "F", "L", false, true, "date", "");

        Reservation res = new Reservation();
        res.customerId = "real-owner";

        when(feedbackRepository.findById(feedbackId)).thenReturn(Optional.of(existing));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        // Caller is "hacker-user", not "real-owner"
        assertThrows(AccessDeniedException.class, () ->
                feedbackService.updateFeedback(feedbackId, "hacker-user", new FeedbackUpdateRequest("new", 4)));
    }

    @Test
    @DisplayName("Should throw AccessDeniedException if viewing feedback for someone else's reservation")
    void getFeedbacksByReservationIdShouldFailForWrongUser() {
        Reservation res = new Reservation();
        res.customerId = "owner@test.com";

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        assertThrows(AccessDeniedException.class, () ->
                feedbackService.getFeedbacksByReservationId("res-1", "stranger@test.com"));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException if reservation status is not allowed (e.g., CANCELED)")
    void createFeedbackShouldFailForInvalidStatus() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = 5;
        req.comment = "Bad";
        req.feedbackType = FeedbackType.CUISINE_EXPERIENCE;

        Reservation res = new Reservation();
        res.status = ReservationStatus.CANCELED; // Not in the allowed EnumSet

        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(res));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("user-1", req));

        assertTrue(ex.getMessage().contains("Reservation status must be IN_PROGRESS, SERVICE_PROVIDED or FINISHED"));
    }

    @Test
    @DisplayName("Should update Waiter rating for SERVICE_QUALITY feedback (Update branch)")
    void updateFeedbackShouldUpdateWaiterRating() throws ItemNotFoundException, AccessDeniedException {
        Feedback existing = new Feedback("f1", "r1", "l1", null, FeedbackType.SERVICE_QUALITY,
                2, "Slow", "F", "L", false, true, "date", "");
        Reservation res = new Reservation();
        res.customerId = "u1";
        res.waiterId = "waiter-77";

        when(feedbackRepository.findById("f1")).thenReturn(Optional.of(existing));
        when(reservationRepository.findById("r1")).thenReturn(Optional.of(res));
        when(feedbackRepository.update(any(), any(), anyInt())).thenReturn(java.time.LocalDateTime.now());

        feedbackService.updateFeedback("f1", "u1", new FeedbackUpdateRequest("Better", 4));

        // Verifies the 'else if' branch for SERVICE_QUALITY
        verify(userRepository).updateWaiterRatingAfterUpdate("waiter-77", 2, 4);
        verify(locationRepository, never()).updateLocationRatingAfterUpdate(any(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("Should update Location rating for CUISINE_EXPERIENCE feedback (Create branch)")
    void createFeedbackShouldUpdateLocationRating() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "r1";
        req.rate = 5;
        req.comment = "Tasty";
        req.feedbackType = FeedbackType.CUISINE_EXPERIENCE;

        Reservation res = new Reservation();
        res.locationId = "loc-5";
        res.status = ReservationStatus.FINISHED;

        when(reservationRepository.findById("r1")).thenReturn(Optional.of(res));
        when(userRepository.findById(anyString())).thenReturn(Optional.of(new User("u1", "e", UserRole.CUSTOMER, "F", "L", null, null, null)));

        feedbackService.createFeedbackByCustomer("u1", req);

        // Verifies the 'if' branch for CUISINE_EXPERIENCE
        verify(locationRepository).updateLocationRatingAfterCreate("loc-5", 5);
        verify(userRepository, never()).updateWaiterRatingAfterCreate(anyString(), anyInt());
    }

    @Test
    @DisplayName("Should return feedback list for a valid reservation (Line 126)")
    void getFeedbacksByReservationIdShouldReturnList() throws ItemNotFoundException, AccessDeniedException {
        String resId = "res-1";
        String email = "owner@test.com";

        Reservation res = new Reservation();
        res.customerId = email;

        List<FeedbackInformation> mockList = List.of(mock(FeedbackInformation.class));

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(res));
        when(feedbackRepository.getFeedbacksByReservationId(resId)).thenReturn(mockList);

        List<FeedbackInformation> result = feedbackService.getFeedbacksByReservationId(resId, email);

        assertNotNull(result);
        assertEquals(1, result.size());
        verify(feedbackRepository).getFeedbacksByReservationId(resId);
    }

    @Test
    @DisplayName("Should throw exception when creation request is null (Line 181)")
    void createFeedbackShouldFailForNullRequest() {
        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", null));
    }

    @Test
    @DisplayName("Should throw exception when reservationId is missing (Line 184)")
    void createFeedbackShouldFailForMissingResId() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = null; // or ""

        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should throw exception when rate is null (Line 187)")
    void createFeedbackShouldFailForNullRate() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = null;

        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    @ParameterizedTest
    @CsvSource({"-1", "0", "6"})
    @DisplayName("Should throw exception when rate is outside 1-5 range (Line 190)")
    void createFeedbackShouldFailForInvalidRateRange(Integer invalidRate) {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = invalidRate;

        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should throw exception when comment is null (Line 193)")
    void createFeedbackShouldFailForNullComment() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = 5;
        req.comment = null;

        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    @Test
    @DisplayName("Should throw exception when feedbackType is null (Line 196)")
    void createFeedbackShouldFailForNullType() {
        FeedbackClientRequest req = new FeedbackClientRequest();
        req.reservationId = "res-1";
        req.rate = 5;
        req.comment = "Good";
        req.feedbackType = null;

        assertThrows(IllegalArgumentException.class, () ->
                feedbackService.createFeedbackByCustomer("c1", req));
    }

    // --- UTILS ---

    @Test
    @DisplayName("parsePage should return 0 for invalid inputs")
    void parsePageShouldHandleInvalidInput() {
        assertEquals(0, FeedbackService.parsePage(Map.of("page", "abc")));
        assertEquals(0, FeedbackService.parsePage(Map.of("page", "-5")));
        assertEquals(5, FeedbackService.parsePage(Map.of("page", "5")));
    }
}