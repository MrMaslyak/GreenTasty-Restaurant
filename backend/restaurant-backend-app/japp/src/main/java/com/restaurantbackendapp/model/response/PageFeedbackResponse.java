package com.restaurantbackendapp.model.response;

import java.util.List;

public class PageFeedbackResponse {
    private List<FeedbackByLocationResponse> content;

    public PageFeedbackResponse(List<FeedbackByLocationResponse> content) {
        this.content = content;
    }

    public List<FeedbackByLocationResponse> getContent() {
        return content;
    }

    public void setContent(List<FeedbackByLocationResponse> content) {
        this.content = content;
    }
}