package com.restaurantbackendapp.model.response.feedback_by_location;

import java.util.List;
public record PageFeedbackListResponse(
        List<FeedbackByLocationResponse> content,
        PageableObject pageable,
        int totalPages,
        int totalElements,
        boolean last,
        boolean first,
        int size,
        int number,
        List<SortObject> sort,
        int numberOfElements,
        boolean empty
) {
    public PageFeedbackListResponse(
            List<FeedbackByLocationResponse> content,
            PageableObject pageable,
            int totalPages,
            int totalElements,
            boolean isFirst,
            boolean isLast
    ) {
        this(
                content,
                pageable,
                totalPages,
                totalElements,
                isLast,
                isFirst,
                pageable.pageSize(),
                pageable.pageNumber(),
                pageable.sort(),
                content.size(),
                content.isEmpty()
        );
    }
}
