package com.restaurantbackendapp.service;

import com.restaurantbackendapp.mapper.UserMapper;
import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.repository.UserRepository;

import java.util.List;
import java.util.stream.Collectors;

public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<CustomerSearchResponse> searchCustomers(String query) {
        List<User> users = userRepository.searchCustomers(query);

        return users.stream()
                .map(UserMapper::toCustomerSearchResponse)
                .collect(Collectors.toList());
    }
}
