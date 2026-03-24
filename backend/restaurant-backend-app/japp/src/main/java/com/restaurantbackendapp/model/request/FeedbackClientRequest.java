package com.restaurantbackendapp.model.request;

import com.restaurantbackendapp.model.enums.FeedbackType;

public class FeedbackClientRequest {
    public String reservationId;
    public Integer rate;
    public String comment;
    public FeedbackType feedbackType;

    public FeedbackClientRequest() {}

    public FeedbackClientRequest(String reservationId, Integer rate,
                                 String comment, FeedbackType feedbackType) {
        this.reservationId = reservationId;
        this.rate = rate;
        this.comment = comment;
        this.feedbackType = feedbackType;
    }

    public String getReservationId() {
        return reservationId;
    }

    public Integer getRate() {
        return rate;
    }

    public String getComment() {
        return comment;
    }

    public FeedbackType getFeedbackType() {
        return feedbackType;
    }
}
