package com.restaurantbackendapp.model.response.feedback_by_location;

public class FeedbackByLocationResponse {
    private String id;
    private int rate;
    private String comment;
    private String userName;
    private String userAvatarUrl;
    private String date;
    private String type;

    public FeedbackByLocationResponse(String id, int rate, String comment, String userName, String userAvatarUrl, String date, String type) {
        this.id = id;
        this.rate = rate;
        this.comment = comment;
        this.userName = userName;
        this.userAvatarUrl = userAvatarUrl;
        this.date = date;
        this.type = type;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getRate() {
        return rate;
    }

    public void setRate(int rate) {
        this.rate = rate;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserAvatarUrl() {
        return userAvatarUrl;
    }

    public void setUserAvatarUrl(String userAvatarUrl) {
        this.userAvatarUrl = userAvatarUrl;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}