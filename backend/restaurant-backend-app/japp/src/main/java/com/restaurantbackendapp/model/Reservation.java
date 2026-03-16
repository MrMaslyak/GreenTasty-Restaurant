package com.restaurantbackendapp.model;


import com.restaurantbackendapp.model.enums.ReservationStatus;

public class Reservation {
    public String reservationId;
    public String customerId;
    public String waiterId;
    public String tableId;
    public String locationId;
    public Integer guestsCount;
    public String startTime;
    public String endTime;
    public ReservationStatus status;
    public Boolean isAnonymous;
    public String createdBy;
    public String createdAt;

    public Reservation(String reservationId, String customerId, String waiterId,
                       String tableId, String locationId, Integer guestsCount,
                       String startTime, String endTime, ReservationStatus status,
                       Boolean isAnonymous, String createdBy, String createdAt) {
        this.reservationId = reservationId;
        this.customerId = customerId;
        this.waiterId = waiterId;
        this.tableId = tableId;
        this.locationId = locationId;
        this.guestsCount = guestsCount;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.isAnonymous = isAnonymous;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }
}
