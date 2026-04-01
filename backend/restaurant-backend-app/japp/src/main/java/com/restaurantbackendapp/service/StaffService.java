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
        System.out.println("[DEBUG Service] Checking for Waiter ID: '" + id + "'");

        if (id == null || id.isEmpty()) {
            System.out.println("[DEBUG Service] ID was null or empty. Throwing exception.");
            throw new IllegalArgumentException("id is null or empty");
        }

        Optional<WaiterResponse> response = staffRepository.getWaiterById(id);

        if (response.isEmpty()) {
            System.out.println("[DEBUG Service] Repository returned empty Optional for ID: " + id);
            throw new IllegalArgumentException("response is null or empty");
        }

        System.out.println("[DEBUG Service] Waiter successfully found in DB.");
        WaiterResponse waiter = response.get();

        String firstName = waiter.firstName() == null ? "" : waiter.firstName();
        String lastName = waiter.lastName() == null ? "" : waiter.lastName();

        String fullName = firstName + " " + lastName;

        String imageUrl  = (!(waiter.imageUrl() == null) && !waiter.imageUrl().isEmpty()) ? waiter.imageUrl() : "";

        Integer ratingCount = waiter.ratingCount() == null ? 0 : waiter.ratingCount();
        Integer ratingSum = waiter.ratingSum() == null ? 0 : waiter.ratingSum();

        Double rating = ratingCount != 0 ? ratingSum / waiter.ratingCount() : -1.0;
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
