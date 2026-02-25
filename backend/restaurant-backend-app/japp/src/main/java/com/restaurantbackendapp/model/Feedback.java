package com.restaurantbackendapp.model;



public class Feedback {
    public String feedbackId;
    public String reservationId;
    public String customerId;
    public String type;
    public Integer rating;
    public String comment;
    public Boolean isAnonymous;
    public Boolean isModerated;
    public String createdAt;
    public String updatedAt;

    public Feedback(String feedbackId, String reservationId, String customerId,
                    String type, Integer rating, String comment,
                    Boolean isAnonymous, Boolean isModerated,
                    String createdAt, String updatedAt) {
        this.feedbackId = feedbackId;
        this.reservationId = reservationId;
        this.customerId = customerId;
        this.type = type;
        this.rating = rating;
        this.comment = comment;
        this.isAnonymous = isAnonymous;
        this.isModerated = isModerated;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}