package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.enums.FeedbackType;
import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.PageFeedbackListResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;
import com.restaurantbackendapp.repository.FeedbackRepository;
import com.restaurantbackendapp.util.PaginationSortUtils;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

public class FeedbackService {
    private final FeedbackRepository feedbackRepository;

    @Inject
    public FeedbackService(FeedbackRepository feedbackRepository) {
        this.feedbackRepository = feedbackRepository;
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
