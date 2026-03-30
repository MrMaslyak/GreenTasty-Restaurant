package com.restaurantbackendapp.service;

import com.restaurantbackendapp.model.User;
import com.restaurantbackendapp.model.enums.UserRole;
import com.restaurantbackendapp.model.response.CustomerSearchResponse;
import com.restaurantbackendapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository);
    }

    @Test
    @DisplayName("Should return mapped CustomerSearchResponse list when repository finds users")
    void searchCustomersShouldReturnMappedResults() {
        // Arrange
        String query = "Illia";
        User user1 = new User(
                "illia@example.com",
                "illia@example.com",
                UserRole.CUSTOMER,
                "Illia",
                "Dev",
                "http://avatar.com/1",
                "2026-03-30T10:00:00",
                "2026-03-30T10:00:00"
        );

        when(userRepository.searchCustomers(query)).thenReturn(List.of(user1));

        List<CustomerSearchResponse> result = userService.searchCustomers(query);

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("illia@example.com", result.get(0).email());

        verify(userRepository).searchCustomers(query);
    }

    @Test
    @DisplayName("Should return empty list when no users match the search query")
    void searchCustomersShouldReturnEmptyListWhenNoMatches() {
        when(userRepository.searchCustomers("Unknown")).thenReturn(Collections.emptyList());

        List<CustomerSearchResponse> result = userService.searchCustomers("Unknown");

        assertTrue(result.isEmpty());
        verify(userRepository).searchCustomers("Unknown");
    }

    @Test
    @DisplayName("Should handle empty query string by returning empty list")
    void searchCustomersShouldHandleEmptyQuery() {
        when(userRepository.searchCustomers("")).thenReturn(Collections.emptyList());

        List<CustomerSearchResponse> result = userService.searchCustomers("");

        assertTrue(result.isEmpty());
    }
}
