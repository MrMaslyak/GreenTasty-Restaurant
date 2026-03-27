package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.dto.ReservationAnalyticsPayload;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.OrderRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;

public class AnalyticsPayloadBuilder {

    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final FeedbackRepository feedbackRepository;

    @Inject
    public AnalyticsPayloadBuilder(ReservationRepository reservationRepository,
                                   OrderRepository orderRepository,
                                   FeedbackRepository feedbackRepository) {
        this.reservationRepository = reservationRepository;
        this.orderRepository = orderRepository;
        this.feedbackRepository = feedbackRepository;
    }

    /**
     * Fetches all related data for a reservation and builds the analytics payload.
     * Returns Optional.empty() if the reservation does not exist.
     */
    public Optional<ReservationAnalyticsPayload> buildPayload(String reservationId) {
        if (reservationId == null || reservationId.isBlank()) {
            return Optional.empty();
        }

        Optional<Reservation> optionalReservation = reservationRepository.findById(reservationId);

        if (optionalReservation.isEmpty()) {
            return Optional.empty();
        }

        Reservation reservation = optionalReservation.get();
        List<FeedbackInformation> feedbacks = feedbackRepository.getFeedbacksByReservationId(reservationId);
        // Reservation can be finished if we have feedbacks
        if (!feedbacks.isEmpty() && reservation.status == ReservationStatus.SERVICE_PROVIDED) {
            reservationRepository.updateStatus(reservationId, ReservationStatus.FINISHED.toString());
        }
        List<Double> orderPrices = orderRepository.getOrderTotalsByReservationId(reservationId);

        Double totalAmount = orderPrices.stream().mapToDouble(Double::doubleValue).sum();

        return Optional.of(new ReservationAnalyticsPayload(
                reservation,
                feedbacks,
                totalAmount,
                orderPrices.size()
        ));
    }
}
