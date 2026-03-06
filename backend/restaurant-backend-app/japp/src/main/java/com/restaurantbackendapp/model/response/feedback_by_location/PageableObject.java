package com.restaurantbackendapp.model.response.feedback_by_location;

import java.util.List;

public record PageableObject(
        int offset,
        int pageSize,
        int pageNumber,
        List<SortObject> sort,
        boolean paged,
        boolean unpaged
) {
    public PageableObject(int pageNumber, int pageSize, List<SortObject> sort) {
        this(pageNumber * pageSize, pageSize, pageNumber, sort, true, false);
    }
}