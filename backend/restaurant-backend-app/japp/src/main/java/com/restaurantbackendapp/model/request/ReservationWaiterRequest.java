package com.restaurantbackendapp.model.request;

import com.restaurantbackendapp.model.enums.ClientType;

public class ReservationWaiterRequest extends ReservationClientRequest {
    public ClientType clientType;
    public String customerId;
}
