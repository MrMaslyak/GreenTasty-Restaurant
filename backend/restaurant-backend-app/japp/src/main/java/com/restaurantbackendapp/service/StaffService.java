package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.model.response.WaiterResponse;
import com.restaurantbackendapp.model.response.WaiterWithRateResponse;
import com.restaurantbackendapp.repository.StaffRepository;

import javax.inject.Inject;
import java.text.DecimalFormat;
import java.util.List;
import java.util.Optional;

public class StaffService {

    private final StaffRepository staffRepository;

    @Inject
    public StaffService(StaffRepository staffRepository) {
        this.staffRepository = staffRepository;
    }

    public WaiterWithRateResponse getWaiterById(String id) {
        if (id == null || id.isEmpty())
            throw new IllegalArgumentException("id is null or empty");

        Optional<WaiterResponse> response = staffRepository.getWaiterById(id);
        if (response.isEmpty())
            throw new IllegalArgumentException("response is null or empty");

        WaiterResponse waiter = response.get();

        if (waiter.firstName() ==  null || waiter.firstName().isEmpty())
            throw new IllegalArgumentException("waiter's firstName is null or empty");

        if (waiter.lastName() ==  null || waiter.lastName().isEmpty())
            throw new IllegalArgumentException("waiter's lastName is null or empty");

        String fullName = waiter.firstName() + " " + waiter.lastName();

        String imageUrl  = "";
        if (!(waiter.imageUrl() == null) && !waiter.imageUrl().isEmpty())
            imageUrl = waiter.imageUrl();

        if(waiter.ratingCount() == null || waiter.ratingSum() == null)
            throw new IllegalArgumentException("waiter's ratingCount is null or empty");

        Double rating = waiter.ratingCount() != 0 ? waiter.ratingSum() / waiter.ratingCount() : -1.0;
        DecimalFormat df = new DecimalFormat("0.00");
        System.out.println(df.format(rating));

        return new WaiterWithRateResponse(
                waiter.id(),
                fullName,
                rating,
                imageUrl
        );
    }
}
