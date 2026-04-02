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

        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("id is null or empty");
        }

        Optional<WaiterResponse> response = staffRepository.getWaiterById(id);

        if (response.isEmpty()) {
            throw new IllegalArgumentException("response is null or empty");
        }

        WaiterResponse waiter = response.get();

        String firstName = waiter.firstName() == null ? "" : waiter.firstName();
        String lastName = waiter.lastName() == null ? "" : waiter.lastName();

        String fullName = firstName + " " + lastName;

        String imageUrl  = (!(waiter.imageUrl() == null) && !waiter.imageUrl().isEmpty()) ? waiter.imageUrl() : "";

        Integer ratingCount = waiter.ratingCount() == null ? 0 : waiter.ratingCount();
        Integer ratingSum = waiter.ratingSum() == null ? 0 : waiter.ratingSum();
        Double rating = -1.0;

        if (ratingSum != null && ratingCount > 0) {
            double rawRating = (double) ratingSum / ratingCount;
            rating = Math.round(rawRating * 10.0) / 10.0;
        }


        return new WaiterWithRateResponse(
                waiter.id(),
                fullName,
                rating,
                imageUrl
        );
    }
}
