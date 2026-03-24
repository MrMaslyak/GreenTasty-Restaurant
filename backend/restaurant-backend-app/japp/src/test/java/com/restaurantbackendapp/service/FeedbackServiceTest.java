package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeedbackService Tests")
public class FeedbackServiceTest {

    @Mock
    private FeedbackRepository feedbackRepository;

    private FeedbackService feedbackService;

    private UserRepository userRepository;
    private ReservationRepository reservationRepository;

    @BeforeEach
    void setUp() {
        feedbackService = new FeedbackService(feedbackRepository, userRepository, reservationRepository);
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
        assertEquals(FeedbackService.tryParseFeedbackType("CUISINE_EXPERIENCE"), FeedbackType.CUISINE_EXPERIENCE);
        assertEquals(FeedbackService.tryParseFeedbackType("SERVICE_QUALITY"), FeedbackType.SERVICE_QUALITY);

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
}