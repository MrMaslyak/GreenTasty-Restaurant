package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.AccessDeniedException;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.model.Feedback;
import com.restaurantbackendapp.model.Reservation;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.enums.ReservationStatus;
import com.restaurantbackendapp.model.request.FeedbackClientRequest;
import com.restaurantbackendapp.model.request.FeedbackUpdateRequest;
import com.restaurantbackendapp.model.response.CreateFeedbackResponse;
import com.restaurantbackendapp.model.response.FeedbackInformation;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import com.restaurantbackendapp.repository.ReservationRepository;
import com.restaurantbackendapp.repository.UserRepository;
import com.restaurantbackendapp.util.PaginationSortUtils;
import org.joda.time.DateTime;

import javax.inject.Inject;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class FeedbackService {
    private final FeedbackRepository feedbackRepository;
    private final ReservationRepository reservationRepository;
    private final LocationRepository locationRepository;
    private final UserRepository userRepository;

    @Inject
    public FeedbackService(FeedbackRepository feedbackRepository,
                           ReservationRepository reservationRepository,
                           LocationRepository locationRepository,
                           UserRepository userRepository) {
        this.feedbackRepository = feedbackRepository;
        this.reservationRepository = reservationRepository;
        this.locationRepository = locationRepository;
        this.userRepository = userRepository;
    }

    public PageFeedbackListResponse getFeedbacks(String locationId, Map<String, String> queryParams, List<String> sortParams) throws ItemNotFoundException {
        if (locationRepository.getLocationById(locationId) == null) {
            throw new ItemNotFoundException("Location with ID " + locationId + " not found");
        }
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
        if (request.rate() != null && (request.rate() < 1 || request.rate() > 5)) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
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

        Integer newRate = (request.rate() != null) ? request.rate() : feedback.rating();
        String newComment = (request.comment() != null) ? request.comment() : feedback.comment();

        if (request.rate() != null) {
            updateRatingAfterUpdate(feedback, reservation, newRate);
        }

        var updatedAt = feedbackRepository.update(feedbackId, newComment, newRate);
        return new Feedback(
                feedback.feedbackId(),
                feedback.reservationId(),
                feedback.locationId(),
                feedback.avatarUrl(),
                feedback.type(),
                newRate,
                newComment,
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

    public CreateFeedbackResponse createFeedbackByCustomer(String customerId, FeedbackClientRequest req) {
        if (req == null)
            throw new IllegalArgumentException("Request is null");

        if (req.getReservationId() == null || req.getReservationId().isEmpty())
            throw new IllegalArgumentException("ReservationId is required");

        if (req.getRate() == null)
            throw new IllegalArgumentException("Rate is required");

        if (req.getRate() < 1 || req.getRate() > 5)
            throw new IllegalArgumentException("Rate must be between 1 and 5");

        if (req.getComment() == null)
            throw new IllegalArgumentException("Comment is required");

        if (req.feedbackType == null)
            throw new IllegalArgumentException("FeedbackType is required");

        Reservation reservation = reservationRepository.findById(req.reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found"));

        // We explicitly allow creating a feedback in FINISHED state because a customer
        // might want to leave 2 separate feedback types (cuisine & service)
        var allowedStates = EnumSet.of(ReservationStatus.IN_PROGRESS, ReservationStatus.SERVICE_PROVIDED, ReservationStatus.FINISHED);
        if (!allowedStates.contains(reservation.status)) {
            throw new IllegalArgumentException("Reservation status must be IN_PROGRESS, SERVICE_PROVIDED or FINISHED for feedbacks to be available.");
        }

        List<FeedbackInformation> listFeedbacks = feedbackRepository.getFeedbacksByReservationId(req.reservationId);

        if (listFeedbacks.stream().anyMatch(f -> f.type() == req.feedbackType)) {
            throw new IllegalStateException("Feedback already exists");
        }

        String locationId = reservation.locationId;

        String createdAt = DateTime.now().toString();

        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found"));

        String firstName = customer.firstName();
        String lastName = customer.lastName();
        String avatarUrl = customer.avatarUrl();


        Feedback feedback = createFeedback(req.reservationId, locationId, avatarUrl, req.feedbackType, req.rate, req.comment,
                firstName, lastName, createdAt);

        updateRatingAfterCreate(req.feedbackType, reservation, req.rate);
        feedbackRepository.save(feedback);

        // Assign FINISHED status to the reservation
        reservationRepository.updateStatus(req.reservationId, ReservationStatus.FINISHED.toString());

        return new CreateFeedbackResponse(feedback.feedbackId(), feedback.reservationId(), feedback.locationId(),
                feedback.type(), feedback.rating(), feedback.comment(), feedback.isAnonymous(),
                feedback.isModerated(), feedback.createdAt());
    }

    private void updateRatingAfterUpdate(Feedback feedback, Reservation reservation, Integer rating) {
        if (feedback.type() == FeedbackType.CUISINE_EXPERIENCE) {
            locationRepository.updateLocationRatingAfterUpdate(feedback.locationId(), feedback.rating(), rating);
        } else if (feedback.type() == FeedbackType.SERVICE_QUALITY) {
            userRepository.updateWaiterRatingAfterUpdate(reservation.waiterId, feedback.rating(), rating);
        }
    }

    private void updateRatingAfterCreate(FeedbackType type,Reservation reservation, Integer rating) {
        if (type == FeedbackType.CUISINE_EXPERIENCE) {
            locationRepository.updateLocationRatingAfterCreate(reservation.locationId, rating);
        } else if (type == FeedbackType.SERVICE_QUALITY) {
            userRepository.updateWaiterRatingAfterCreate(reservation.waiterId, rating);
        }
    }

    private Feedback createFeedback(String reservationId,
                                    String locationId,
                                    String avatarUrl,
                                    FeedbackType type,
                                    Integer rating,
                                    String comment,
                                    String firstName,
                                    String lastName,
                                    String createdAt
    ) {
        return new Feedback(
                UUID.randomUUID().toString(),
                reservationId,
                locationId,
                avatarUrl,
                type,
                rating,
                comment,
                firstName,
                lastName,
                false,
                true,
                createdAt,
                ""
        );
    }
}
