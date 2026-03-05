package com.restaurantbackendapp.model.response.feedback_by_location;

import java.util.List;

public class PageFeedbackListResponse {
    private List<FeedbackByLocationResponse> content;
    private PageableObject pageable;
    private int totalPages;
    private int totalElements;
    private boolean last;
    private boolean first;
    private int size;
    private int number;
    private List<SortObject> sort;
    private int numberOfElements;
    private boolean empty;

    public PageFeedbackListResponse(List<FeedbackByLocationResponse> content,
                                    PageableObject pageable,
                                    int totalPages,
                                    int totalElements,
                                    boolean isFirst,
                                    boolean isLast) {
        this.content = content;
        this.pageable = pageable;
        this.totalPages = totalPages;
        this.totalElements = totalElements;
        this.last = isLast;
        this.first = isFirst;
        this.size = pageable.getPageSize();
        this.number = pageable.getPageNumber();
        this.sort = pageable.getSort();
        this.numberOfElements = content.size();
        this.empty = content.isEmpty();
    }

    public List<FeedbackByLocationResponse> getContent() { return content; }
    public PageableObject getPageable() { return pageable; }
    public int getTotalPages() { return totalPages; }
    public int getTotalElements() { return totalElements; }
    public boolean isLast() { return last; }
    public boolean isFirst() { return first; }
    public int getSize() { return size; }
    public int getNumber() { return number; }
    public List<SortObject> getSort() { return sort; }
    public int getNumberOfElements() { return numberOfElements; }
    public boolean isEmpty() { return empty; }
}