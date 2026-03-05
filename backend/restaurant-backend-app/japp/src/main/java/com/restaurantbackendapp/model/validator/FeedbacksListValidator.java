package com.restaurantbackendapp.model.validator;

import java.util.Map;

public class FeedbacksListValidator {

    public static boolean isValidFeedbackType(String type) {
        return type != null && (type.equals("CUISINE_EXPERIENCE") || type.equals("SERVICE_QUALITY"));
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
            } catch (NumberFormatException ignored) {}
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
            } catch (NumberFormatException ignored) {}
        }
        return size > 0 ? size : 20;
    }
}