package com.restaurantbackendapp.model.response.feedback_by_location;

import java.util.List;
public record PageFeedbackListResponse(
        List<FeedbackByLocationResponse> content,
        int totalPages,
        boolean last,
        List<SortObject> sort,
        int numberOfElements) {
}
