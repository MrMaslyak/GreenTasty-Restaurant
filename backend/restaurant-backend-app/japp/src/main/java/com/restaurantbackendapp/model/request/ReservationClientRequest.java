package com.restaurantbackendapp.model.request;

public class ReservationClientRequest {
    public String locationId;
    public String tableNumber;
    public String date;
    public String guestsNumber;
    public String timeFrom;
    public String timeTo;

    public ReservationClientRequest() {}

    public ReservationClientRequest(String locationId, String tableNumber, String date, String guestsNumber, String timeFrom, String timeTo) {
        this.locationId = locationId;
        this.tableNumber = tableNumber;
        this.date = date;
        this.guestsNumber = guestsNumber;
        this.timeFrom = timeFrom;
        this.timeTo = timeTo;
    }

    public String getLocationId() {
        return locationId;
    }

    public String getTableNumber() {
        return tableNumber;
    }

    public String getDate() {
        return date;
    }

    public String getGuestsNumber() {
        return guestsNumber;
    }

    public String getTimeFrom() {
        return timeFrom;
    }

    public String getTimeTo() {
        return timeTo;
    }
}
