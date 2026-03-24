package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.util.PaginationSortUtils;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

public class FeedbackService {
    private final FeedbackRepository feedbackRepository;
    private final ReservationRepository reservationRepository;

    @Inject
    public FeedbackService(FeedbackRepository feedbackRepository, ReservationRepository reservationRepository) {
        this.feedbackRepository = feedbackRepository;
        this.reservationRepository = reservationRepository;
    }

    public PageFeedbackListResponse getFeedbacks(String locationId, Map<String, String> queryParams, List<String> sortParams) {
        String typeStr = queryParams != null ? queryParams.get("type") : null;
        FeedbackType type = tryParseFeedbackType(typeStr);
        if (type == null) {
            throw new IllegalArgumentException("Missing or invalid 'type' query parameter. Must be CUISINE_EXPERIENCE or SERVICE_QUALITY");
        }

        //Parse pagination parameters (with default values)
        int page = parsePage(queryParams);
        int size = parseSize(queryParams);

        List<FeedbackByLocationResponse> feedbacks = feedbackRepository.getFeedbacksByLocationIdIndex(locationId, type);

        PaginationSortUtils.sortFeedbacks(feedbacks, sortParams);

        List<FeedbackByLocationResponse> pagedFeedbacks = PaginationSortUtils.getPage(feedbacks, page, size);

        //Calculating metadata for the response
        int totalElements = feedbacks.size();
        int totalPages = (int) Math.ceil((double) totalElements / size);
        boolean isLast = (totalPages == 0 || page >= totalPages - 1);
        List<SortObject> sortObjects = PaginationSortUtils.parseSortObjects(sortParams);

        return new PageFeedbackListResponse(
                pagedFeedbacks,
                totalPages,
                isLast,
                sortObjects,
                pagedFeedbacks.size()
        );
    }

    /**
     * Updates an existing feedback in the database.
     *
     * @param feedbackId ID of the feedback to update
     * @param userId     ID of the user who requests the update
     * @param request    Request for update
     * @return The updated Feedback object
     * @throws ItemNotFoundException If the feedback with requested ID is not found or if the reservation referenced by the feedback is not found
     * @throws AccessDeniedException If the feedback is anonymous or if it belongs to another user
     */
    public Feedback updateFeedback(String feedbackId, String userId, FeedbackUpdateRequest request) throws ItemNotFoundException, AccessDeniedException {
        var feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ItemNotFoundException(String.format("Feedback with ID %s not found.", feedbackId)));

        if (feedback.isAnonymous()) {
            throw new AccessDeniedException("Cannot modify anonymous feedback.");
        }

        var reservation = reservationRepository.findById(feedback.reservationId())
                .orElseThrow(
                        () -> {
                            var msg = String.format("Reservation %s, referenced by feedback %s not found.", feedback.reservationId(), feedbackId);
                            return new ItemNotFoundException(msg);
                        });

        if (!reservation.customerId.equals(userId)) {
            throw new AccessDeniedException("Cannot modify another user's feedback.");
        }

        var updatedAt = feedbackRepository.update(feedbackId, request.comment(), request.rating());
        return new Feedback(
                feedback.feedbackId(),
                feedback.reservationId(),
                feedback.locationId(),
                feedback.avatarUrl(),
                feedback.type(),
                request.rating(),
                request.comment(),
                feedback.firstName(),
                feedback.lastName(),
                feedback.isAnonymous(),
                feedback.isModerated(),
                feedback.createdAt(),
                updatedAt.toString()
        );
    }

    public List<FeedbackInformation> getFeedbacksByReservationId(String reservationId, String userEmail) throws ItemNotFoundException, AccessDeniedException {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ItemNotFoundException("Reservation not found"));

        if (!reservation.customerId.equals(userEmail)) {
            throw new AccessDeniedException("You do not have permission to view feedbacks for this reservation.");
        }

        return feedbackRepository.getFeedbacksByReservationId(reservationId);
    }

    /**
     * Try to parse FeedbackType from a string.
     *
     * @param type The string to parse
     * @return FeedbackType value if successful, null if no such value exists
     */
    public static FeedbackType tryParseFeedbackType(String type) {
        try {
            return FeedbackType.valueOf(type);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    /**
     * Safely extracts the 'page' parameter from the query string.
     * Defaults to 0 (the first page) if the parameter is missing, invalid, or negative.
     */
    public static int parsePage(Map<String, String> queryParams) {
        int page = 0;
        if (queryParams != null && queryParams.containsKey("page")) {
            try {
                page = Integer.parseInt(queryParams.get("page"));
            } catch (NumberFormatException ignored) {
            }
        }
        return Math.max(page, 0);
    }

    /**
     * Safely extracts the 'size' parameter from the query string.
     * Defaults to 20 if the parameter is missing or invalid, ensuring it remains a positive number.
     */
    public static int parseSize(Map<String, String> queryParams) {
        int size = 20;
        if (queryParams != null && queryParams.containsKey("size")) {
            try {
                size = Integer.parseInt(queryParams.get("size"));
            } catch (NumberFormatException ignored) {
            }
        }
        return size > 0 ? size : 20;
    }
}
