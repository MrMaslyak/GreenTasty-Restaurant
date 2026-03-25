package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeedbackService Tests")
public class FeedbackServiceTest {

    @Mock
    private FeedbackRepository feedbackRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private UserRepository userRepository;

    private FeedbackService feedbackService;

    @BeforeEach
    void setUp() {
        feedbackService = new FeedbackService(feedbackRepository, reservationRepository, locationRepository, userRepository);
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when type is invalid or missing")
    void shouldThrowExceptionForInvalidType() {
        Map<String, String> invalidParams = Map.of("type", "INVALID_TYPE");
        Map<String, String> missingParams = Map.of();

        assertThrows(IllegalArgumentException.class, () -> feedbackService.getFeedbacks("loc-1", invalidParams, null));
        assertThrows(IllegalArgumentException.class, () -> feedbackService.getFeedbacks("loc-1", missingParams, null));
        assertThrows(IllegalArgumentException.class, () -> feedbackService.getFeedbacks("loc-1", null, null));
    }

    @Test
    @DisplayName("Should calculate pagination metadata correctly for first page")
    void shouldCalculatePaginationCorrectly() {
        List<FeedbackByLocationResponse> mockFeedbacks = new ArrayList<>();
        for (int i = 0; i < 23; i++) {
            mockFeedbacks.add(new FeedbackByLocationResponse("fb" + i, 5, "Comment", "User", "url", "2026"));
        }

        when(feedbackRepository.getFeedbacksByLocationIdIndex(eq("loc-1"), any())).thenReturn(mockFeedbacks);

        Map<String, String> queryParams = Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "7");
        PageFeedbackListResponse response = feedbackService.getFeedbacks("loc-1", queryParams, null);

        assertEquals(7, response.numberOfElements());
        assertEquals(4, response.totalPages());
        assertFalse(response.last());
    }

    @Test
    @DisplayName("Should set isLast correctly on the last page")
    void shouldSetIsLastOnLastPage() {
        List<FeedbackByLocationResponse> mockFeedbacks = new ArrayList<>();
        for (int i = 0; i < 23; i++) {
            mockFeedbacks.add(new FeedbackByLocationResponse("fb" + i, 5, "Comment", "User", "url", "2026"));
        }
        when(feedbackRepository.getFeedbacksByLocationIdIndex(eq("loc-1"), any())).thenReturn(mockFeedbacks);

        Map<String, String> queryParams = Map.of("type", "CUISINE_EXPERIENCE", "page", "3", "size", "7");
        PageFeedbackListResponse response = feedbackService.getFeedbacks("loc-1", queryParams, null);

        assertEquals(2, response.numberOfElements());
        assertEquals(4, response.totalPages());
        assertTrue(response.last());
    }

    @Test
    @DisplayName("Should handle empty list correctly")
    void shouldHandleEmptyList() {
        when(feedbackRepository.getFeedbacksByLocationIdIndex(eq("loc-1"), any())).thenReturn(Collections.emptyList());

        Map<String, String> queryParams = Map.of("type", "CUISINE_EXPERIENCE", "page", "0", "size", "20");
        PageFeedbackListResponse response = feedbackService.getFeedbacks("loc-1", queryParams, null);

        assertEquals(0, response.numberOfElements());
        assertEquals(0, response.totalPages());
        assertTrue(response.last());
    }

    @Test
    @DisplayName("Should validate feedback types correctly (including edge cases)")
    void shouldValidateFeedbackTypes() {
        assertEquals(FeedbackType.CUISINE_EXPERIENCE, FeedbackService.tryParseFeedbackType("CUISINE_EXPERIENCE"));
        assertEquals(FeedbackType.SERVICE_QUALITY, FeedbackService.tryParseFeedbackType("SERVICE_QUALITY"));

        assertNull(FeedbackService.tryParseFeedbackType("INVALID_TYPE"));
        assertNull(FeedbackService.tryParseFeedbackType(""));
        assertNull(FeedbackService.tryParseFeedbackType("   "));
        assertNull(FeedbackService.tryParseFeedbackType(null));
        assertNull(FeedbackService.tryParseFeedbackType("cuisine_experience")); // case-sensitivity
    }

    @Test
    @DisplayName("Should parse page safely handling all edge cases (defaults, negatives, MIN_VALUE, scientific)")
    void shouldParsePageSafely() {
        assertEquals(5, FeedbackService.parsePage(Map.of("page", "5")));
        assertEquals(0, FeedbackService.parsePage(Map.of("page", "0")));

        assertEquals(0, FeedbackService.parsePage(Map.of("page", "-5")));
        assertEquals(0, FeedbackService.parsePage(Map.of("page", String.valueOf(Integer.MIN_VALUE))));

        assertEquals(0, FeedbackService.parsePage(Map.of("page", "invalid")));
        assertEquals(0, FeedbackService.parsePage(Map.of("page", "1e5"))); // науковий формат
        assertEquals(0, FeedbackService.parsePage(Map.of("page", "")));

        assertEquals(0, FeedbackService.parsePage(null));
        assertEquals(0, FeedbackService.parsePage(Map.of()));
    }

    @Test
    @DisplayName("Should parse size safely handling all edge cases (defaults, negatives, MIN_VALUE, scientific)")
    void shouldParseSizeSafely() {
        assertEquals(50, FeedbackService.parseSize(Map.of("size", "50")));

        assertEquals(20, FeedbackService.parseSize(Map.of("size", "0")));
        assertEquals(20, FeedbackService.parseSize(Map.of("size", "-5")));
        assertEquals(20, FeedbackService.parseSize(Map.of("size", String.valueOf(Integer.MIN_VALUE))));

        assertEquals(20, FeedbackService.parseSize(Map.of("size", "invalid")));
        assertEquals(20, FeedbackService.parseSize(Map.of("size", "1e5"))); // науковий формат
        assertEquals(20, FeedbackService.parseSize(Map.of("size", "")));

        assertEquals(20, FeedbackService.parseSize(null));
        assertEquals(20, FeedbackService.parseSize(Map.of()));
    }

    @Test
    @DisplayName("Should handle sorting parameters and map SortObjects correctly")
    void shouldHandleSortParameters() {
        // Arrange
        List<FeedbackByLocationResponse> mockFeedbacks = new ArrayList<>();
        mockFeedbacks.add(new FeedbackByLocationResponse("fb1", 5, "Great", "User", "url", "2026-03-01"));
        mockFeedbacks.add(new FeedbackByLocationResponse("fb2", 4, "Good", "User", "url", "2026-03-02"));

        when(feedbackRepository.getFeedbacksByLocationIdIndex(eq("loc-1"), any())).thenReturn(mockFeedbacks);

        Map<String, String> queryParams = Map.of("type", "SERVICE_QUALITY", "page", "0", "size", "10");

        List<String> sortParams = List.of("createdAt,desc", "rate,asc");

        // Act
        PageFeedbackListResponse response = feedbackService.getFeedbacks("loc-1", queryParams, sortParams);

        // Assert
        assertEquals(2, response.numberOfElements());

        assertEquals(2, response.sort().size());
        assertEquals("createdAt", response.sort().get(0).property());
        assertEquals("DESC", response.sort().get(0).direction());
        assertEquals("rate", response.sort().get(1).property());
        assertEquals("ASC", response.sort().get(1).direction());
    }

    @Test
    @DisplayName("Should update feedback when it belongs to the requesting user")
    void shouldUpdateFeedbackWhenOwnedByRequestingUser() throws ItemNotFoundException, AccessDeniedException {
        Feedback existingFeedback = feedback("fb-1", "res-1", false);
        Reservation reservation = reservation("res-1", "user-1");
        FeedbackUpdateRequest request = new FeedbackUpdateRequest("Updated comment", 4);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 3, 24, 10, 15, 30);

        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(existingFeedback));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));
        when(feedbackRepository.update("fb-1", "Updated comment", 4)).thenReturn(updatedAt);

        Feedback result = feedbackService.updateFeedback("fb-1", "user-1", request);

        assertEquals("fb-1", result.feedbackId());
        assertEquals("res-1", result.reservationId());
        assertEquals("loc-1", result.locationId());
        assertEquals("avatar-url", result.avatarUrl());
        assertEquals(FeedbackType.SERVICE_QUALITY, result.type());
        assertEquals(4, result.rating());
        assertEquals("Updated comment", result.comment());
        assertEquals("John", result.firstName());
        assertEquals("Doe", result.lastName());
        assertFalse(result.isAnonymous());
        assertFalse(result.isModerated());
        assertEquals("2026-03-01T09:00:00", result.createdAt());
        assertEquals(updatedAt.toString(), result.updatedAt());

        verify(feedbackRepository).findById("fb-1");
        verify(reservationRepository).findById("res-1");
        verify(feedbackRepository).update("fb-1", "Updated comment", 4);
    }

    @Test
    @DisplayName("Should throw ItemNotFoundException when feedback does not exist")
    void shouldThrowWhenFeedbackNotFound() {
        when(feedbackRepository.findById("missing-feedback")).thenReturn(Optional.empty());

        ItemNotFoundException exception = assertThrows(
                ItemNotFoundException.class,
                () -> feedbackService.updateFeedback("missing-feedback", "user-1", new FeedbackUpdateRequest("Updated comment", 4))
        );

        assertEquals("Feedback with ID missing-feedback not found.", exception.getMessage());
        verify(feedbackRepository).findById("missing-feedback");
        verifyNoInteractions(reservationRepository);
        verify(feedbackRepository, never()).update(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should deny updates for anonymous feedback without loading reservation")
    void shouldDenyUpdateForAnonymousFeedback() {
        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(feedback("fb-1", "res-1", true)));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> feedbackService.updateFeedback("fb-1", "user-1", new FeedbackUpdateRequest("Updated comment", 4))
        );

        assertEquals("Cannot modify anonymous feedback.", exception.getMessage());
        verify(feedbackRepository).findById("fb-1");
        verifyNoInteractions(reservationRepository);
        verify(feedbackRepository, never()).update(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should throw ItemNotFoundException when feedback reservation is missing")
    void shouldThrowWhenReservationReferencedByFeedbackNotFound() {
        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(feedback("fb-1", "res-404", false)));
        when(reservationRepository.findById("res-404")).thenReturn(Optional.empty());

        ItemNotFoundException exception = assertThrows(
                ItemNotFoundException.class,
                () -> feedbackService.updateFeedback("fb-1", "user-1", new FeedbackUpdateRequest("Updated comment", 4))
        );

        assertEquals("Reservation res-404, referenced by feedback fb-1 not found.", exception.getMessage());
        verify(feedbackRepository).findById("fb-1");
        verify(reservationRepository).findById("res-404");
        verify(feedbackRepository, never()).update(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should deny updates when feedback belongs to another user")
    void shouldDenyUpdateWhenFeedbackBelongsToAnotherUser() {
        when(feedbackRepository.findById("fb-2")).thenReturn(Optional.of(feedback("fb-2", "res-2", false)));
        when(reservationRepository.findById("res-2")).thenReturn(Optional.of(reservation("res-2", "another-user")));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> feedbackService.updateFeedback("fb-2", "user-1", new FeedbackUpdateRequest("Updated comment", 4))
        );

        assertEquals("Cannot modify another user's feedback.", exception.getMessage());
        verify(feedbackRepository).findById("fb-2");
        verify(reservationRepository).findById("res-2");
        verify(feedbackRepository, never()).update(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should deny updates when requester user id is null")
    void shouldDenyUpdateWhenRequesterUserIdIsNull() {
        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(feedback("fb-1", "res-1", false)));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation("res-1", "user-1")));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> feedbackService.updateFeedback("fb-1", null, new FeedbackUpdateRequest("Updated comment", 4))
        );

        assertEquals("Cannot modify another user's feedback.", exception.getMessage());
        verify(feedbackRepository).findById("fb-1");
        verify(reservationRepository).findById("res-1");
        verify(feedbackRepository, never()).update(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("Should update feedback with new comment when comment is provided")
    void shouldUpdateFeedbackWithNewComment() throws ItemNotFoundException, AccessDeniedException {
        Feedback existingFeedback = feedback("fb-1", "res-1", false);
        Reservation reservation = reservation("res-1", "user-1");
        FeedbackUpdateRequest request = new FeedbackUpdateRequest("New comment", 4);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 3, 24, 10, 15, 30);

        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(existingFeedback));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));
        when(feedbackRepository.update("fb-1", "New comment", 4)).thenReturn(updatedAt);

        Feedback result = feedbackService.updateFeedback("fb-1", "user-1", request);

        assertEquals("New comment", result.comment());
        assertEquals(4, result.rating());
        verify(feedbackRepository).update("fb-1", "New comment", 4);
    }

    @Test
    @DisplayName("Should update feedback with null comment when comment is not provided")
    void shouldUpdateFeedbackWithNullComment() throws ItemNotFoundException, AccessDeniedException {
        Feedback existingFeedback = feedback("fb-1", "res-1", false);
        Reservation reservation = reservation("res-1", "user-1");
        FeedbackUpdateRequest request = new FeedbackUpdateRequest(null, 4);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 3, 24, 10, 15, 30);

        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(existingFeedback));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));
        when(feedbackRepository.update("fb-1", null, 4)).thenReturn(updatedAt);

        Feedback result = feedbackService.updateFeedback("fb-1", "user-1", request);

        assertNull(result.comment());
        assertEquals(4, result.rating());
        verify(feedbackRepository).update("fb-1", null, 4);
    }

    @Test
    @DisplayName("Should update feedback with empty comment when comment is empty string")
    void shouldUpdateFeedbackWithEmptyComment() throws ItemNotFoundException, AccessDeniedException {
        Feedback existingFeedback = feedback("fb-1", "res-1", false);
        Reservation reservation = reservation("res-1", "user-1");
        FeedbackUpdateRequest request = new FeedbackUpdateRequest("", 5);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 3, 24, 10, 15, 30);

        when(feedbackRepository.findById("fb-1")).thenReturn(Optional.of(existingFeedback));
        when(reservationRepository.findById("res-1")).thenReturn(Optional.of(reservation));
        when(feedbackRepository.update("fb-1", "", 5)).thenReturn(updatedAt);

        Feedback result = feedbackService.updateFeedback("fb-1", "user-1", request);

        assertEquals("", result.comment());
        assertEquals(5, result.rating());
        verify(feedbackRepository).update("fb-1", "", 5);
    }

    /**
     * Creates a feedback with feedbackId, reservationId, isAnonymous.
     * All other fields are generic.
     */
    private static Feedback feedback(String feedbackId, String reservationId, boolean isAnonymous) {
        return new Feedback(
                feedbackId,
                reservationId,
                "loc-1",
                "avatar-url",
                FeedbackType.SERVICE_QUALITY,
                5,
                "Original comment",
                "John",
                "Doe",
                isAnonymous,
                false,
                "2026-03-01T09:00:00",
                "2026-03-01T09:00:00"
        );
    }

    /**
     * Creates a reservation with reservationId and customerId.
     * All other fields are generic.
     */
    private static Reservation reservation(String reservationId, String customerId) {
        return new Reservation(
                reservationId,
                customerId,
                "waiter-1",
                "table-1",
                "loc-1",
                2,
                "2026-03-01T18:00:00",
                "2026-03-01T20:00:00",
                ReservationStatus.RESERVED,
                false,
                UserRole.CUSTOMER,
                "2026-02-20T10:00:00"
        );
    }
}