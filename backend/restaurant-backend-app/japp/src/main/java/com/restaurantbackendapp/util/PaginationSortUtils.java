package com.restaurantbackendapp.util;

import com.restaurantbackendapp.model.response.feedback_by_location.FeedbackByLocationResponse;
import com.restaurantbackendapp.model.response.feedback_by_location.SortObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Utility class responsible for in-memory pagination and dynamic multi-level sorting.
 * Since DynamoDB does not natively support complex dynamic sorting and offset-based pagination,
 * these operations are performed in memory after fetching the complete dataset.
 */
public class PaginationSortUtils {

    /**
     * Sorts the provided list of feedbacks in-place based on a list of string rules.
     * Supports multi-level sorting (e.g., first by rate descending, then by date ascending).
     *
     * @param feedbacks The raw list of feedbacks fetched from the database.
     * @param sortParams A list of sort rules in the format "property,direction" (e.g., "rate,desc").
     */
    public static void sortFeedbacks(List<FeedbackByLocationResponse> feedbacks, List<String> sortParams) {
        if (sortParams == null || sortParams.isEmpty()) return; // No sorting required

        Comparator<FeedbackByLocationResponse> combinedComparator = null;

        for (String sortRule : sortParams) {
            String[] parts = sortRule.split(",");
            String field = parts[0].trim();
            boolean isDesc = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc");

            Comparator<FeedbackByLocationResponse> currentComparator = null;

            if ("date".equalsIgnoreCase(field)) {
                currentComparator = Comparator.comparing(FeedbackByLocationResponse::getDate, Comparator.nullsLast(String::compareTo));
            } else if ("rate".equalsIgnoreCase(field)) {
                currentComparator = Comparator.comparingInt(FeedbackByLocationResponse::getRate);
            }

            if (currentComparator != null) {
                if (isDesc) {
                    currentComparator = currentComparator.reversed();
                }

                combinedComparator = (combinedComparator == null)
                        ? currentComparator
                        : combinedComparator.thenComparing(currentComparator);
            }
        }

        if (combinedComparator != null) {
            feedbacks.sort(combinedComparator);
        }
    }

    /**
     * Converts raw URL sort parameters into a list of SortObject DTOs.
     * This is required to populate the 'sort' metadata in the paginated JSON response,
     * ensuring the frontend knows exactly which sorting rules were applied.
     */
    public static List<SortObject> parseSortObjects(List<String> sortParams) {
        List<SortObject> sortObjects = new ArrayList<>();
        if (sortParams != null) {
            for (String sortRule : sortParams) {
                String[] parts = sortRule.split(",");
                String property = parts[0].trim();
                boolean isAscending = parts.length == 1 || !parts[1].trim().equalsIgnoreCase("desc");
                String direction = isAscending ? "ASC" : "DESC";

                sortObjects.add(new SortObject(direction, property, isAscending));
            }
        }
        return sortObjects;
    }

    /**
     * Extracts a specific "page" (sub-list) from the full list of elements.
     * Safely calculates the offset and prevents IndexOutOfBounds exceptions.
     *
     * @param feedbacks The full (usually sorted) list of items.
     * @param page The zero-based page index.
     * @param size The number of items per page.
     * @return A sliced sub-list containing only the items for the requested page.
     */
    public static List<FeedbackByLocationResponse> getPage(List<FeedbackByLocationResponse> feedbacks, int page, int size) {
        int totalElements = feedbacks.size();
        int startItem = page * size;
        int endItem = Math.min(startItem + size, totalElements);

        if (startItem >= totalElements) {
            return new ArrayList<>();
        }

        return feedbacks.subList(startItem, endItem);
    }
}