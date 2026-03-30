package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.OrderRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticsPayloadBuilderTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private FeedbackRepository feedbackRepository;

    private AnalyticsPayloadBuilder payloadBuilder;

    @BeforeEach
    void setUp() {
        payloadBuilder = new AnalyticsPayloadBuilder(reservationRepository, orderRepository, feedbackRepository);
    }

    @Test
    @DisplayName("Should return empty Optional when reservationId is null or blank")
    void shouldReturnEmptyWhenIdIsInvalid() {
        assertTrue(payloadBuilder.buildPayload(null).isEmpty());
        assertTrue(payloadBuilder.buildPayload("   ").isEmpty());

        verifyNoInteractions(reservationRepository, orderRepository, feedbackRepository);
    }

    @Test
    @DisplayName("Should return empty Optional when reservation is not found in database")
    void shouldReturnEmptyWhenReservationNotFound() {
        when(reservationRepository.findById("res-1")).thenReturn(Optional.empty());

        Optional<ReservationAnalyticsPayload> result = payloadBuilder.buildPayload("res-1");

        assertTrue(result.isEmpty());
        verify(reservationRepository).findById("res-1");
        verifyNoInteractions(orderRepository, feedbackRepository);
    }

    @Test
    @DisplayName("Should successfully aggregate reservation, feedback, and order data")
    void shouldBuildCompletePayloadSuccessfully() {
        String resId = "res-123";
        Reservation mockReservation = new Reservation();
        mockReservation.reservationId = resId;

        List<FeedbackInformation> mockFeedbacks = List.of(
                mock(FeedbackInformation.class),
                mock(FeedbackInformation.class)
        );

        List<Double> mockOrderPrices = List.of(50.0, 25.5, 10.0); // Total: 85.5

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(mockReservation));
        when(feedbackRepository.getFeedbacksByReservationId(resId)).thenReturn(mockFeedbacks);
        when(orderRepository.getOrderTotalsByReservationId(resId)).thenReturn(mockOrderPrices);

        Optional<ReservationAnalyticsPayload> result = payloadBuilder.buildPayload(resId);

        assertTrue(result.isPresent());
        ReservationAnalyticsPayload payload = result.get();

        assertEquals(mockReservation, payload.reservation());
        assertEquals(mockFeedbacks, payload.feedbacks());
        assertEquals(3, payload.ordersCount());
        assertEquals(85.5, payload.totalOrdersAmount());

        verify(reservationRepository).findById(resId);
        verify(feedbackRepository).getFeedbacksByReservationId(resId);
        verify(orderRepository).getOrderTotalsByReservationId(resId);
    }

    @Test
    @DisplayName("Should handle cases with zero orders and zero feedback")
    void shouldHandleEmptyDataGracefully() {
        String resId = "res-empty";
        Reservation mockReservation = new Reservation();

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(mockReservation));
        when(feedbackRepository.getFeedbacksByReservationId(resId)).thenReturn(Collections.emptyList());
        when(orderRepository.getOrderTotalsByReservationId(resId)).thenReturn(Collections.emptyList());

        Optional<ReservationAnalyticsPayload> result = payloadBuilder.buildPayload(resId);

        assertTrue(result.isPresent());
        assertEquals(0.0, result.get().totalOrdersAmount());
        assertEquals(0, result.get().ordersCount());
        assertTrue(result.get().feedbacks().isEmpty());
    }
}
