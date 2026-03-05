package com.restaurantbackendapp.model.response.feedback_by_location;

import java.util.List;

public class PageableObject {
    private int offset;
    private int pageSize;
    private int pageNumber;
    private List<SortObject> sort;
    private boolean paged;
    private boolean unpaged;

    public PageableObject(int pageNumber, int pageSize, List<SortObject> sort) {
        this.pageNumber = pageNumber;
        this.pageSize = pageSize;
        this.offset = pageNumber * pageSize;
        this.sort = sort;
        this.paged = true;
        this.unpaged = false;
    }

    public int getOffset() { return offset; }
    public int getPageSize() { return pageSize; }
    public int getPageNumber() { return pageNumber; }
    public List<SortObject> getSort() { return sort; }
    public boolean isPaged() { return paged; }
    public boolean isUnpaged() { return unpaged; }
}