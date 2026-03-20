package com.restaurantbackendapp.service;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.repository.DishRepository;
import com.restaurantbackendapp.repository.LocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DishService Tests")
public class DishServiceTest {

    @Mock
    private DishRepository dishRepository;

    @Mock
    private LocationRepository locationRepository;

    @Mock
    private LambdaLogger logger;

    private DishService dishService;

    @BeforeEach
    void setUp() {
        dishService = new DishService(dishRepository, locationRepository);
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ getPopularDishes()
    // =========================================================================================

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldReturn200WithDishesSortedByOrderCount
     * та shouldReturnAtMost4Dishes.
     * Підкореговано: Замість перевірки сортування (яке тепер робить база даних/репозиторій),
     * ми перевіряємо, чи сервіс передає правильні бізнес-параметри (поріг 10, ліміт 4) в репозиторій
     * і повертає отриманий результат.
     */
    @Test
    @DisplayName("Should return popular dishes using correct threshold and limit")
    void shouldReturnPopularDishesWithCorrectParams() {
        // Given
        List<DishResponse> mockDishes = Arrays.asList(
                new DishResponse("dish-1", "Dish 1", 10.0, 200, "url1"),
                new DishResponse("dish-2", "Dish 2", 15.0, 300, "url2")
        );
        // Перевіряємо, що сервіс викликає репозиторій з хардкодними 10 та 4
        when(dishRepository.getPopularDishes(10, 4)).thenReturn(mockDishes);

        // When
        List<DishResponse> result = dishService.getPopularDishes();

        // Then
        assertEquals(2, result.size());
        assertEquals("dish-1", result.get(0).id());
        verify(dishRepository, times(1)).getPopularDishes(10, 4);
    }

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldReturn200WithEmptyListWhenNoDishesArePopular
     * Підкореговано: Перевірка правильної поведінки сервісу, коли репозиторій повертає порожній список.
     */
    @Test
    @DisplayName("Should return empty list when repository finds no popular dishes")
    void shouldReturnEmptyListWhenNoPopularDishes() {
        // Given
        when(dishRepository.getPopularDishes(10, 4)).thenReturn(Collections.emptyList());

        // When
        List<DishResponse> result = dishService.getPopularDishes();

        // Then
        assertTrue(result.isEmpty());
        verify(dishRepository, times(1)).getPopularDishes(10, 4);
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ getSpecialityDishes()
    // =========================================================================================

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn200WithSpecialityDishesWhenLocationExists
     * Підкореговано: Перевіряємо, що коли LocationRepository підтверджує існування локації (true),
     * сервіс викликає DishRepository і повертає список страв.
     */
    @Test
    @DisplayName("Should return speciality dishes when location exists")
    void shouldReturnSpecialityDishesWhenLocationExists() throws ItemNotFoundException {
        // Given
        String locationId = "loc-123";
        List<DishResponse> mockDishes = Arrays.asList(
                new DishResponse("dish-sp-1", "Lobster", 45.0, 400, "url1")
        );

        when(locationRepository.locationExists(locationId, logger)).thenReturn(true);
        when(dishRepository.getSpecialityDishes(locationId)).thenReturn(mockDishes);

        // When
        List<DishResponse> result = dishService.getSpecialityDishes(locationId, logger);

        // Then
        assertEquals(1, result.size());
        assertEquals("dish-sp-1", result.get(0).id());
        verify(locationRepository, times(1)).locationExists(locationId, logger);
        verify(dishRepository, times(1)).getSpecialityDishes(locationId);
    }

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn404WhenLocationDoesNotExist
     * Підкореговано: Замість перевірки HTTP-статусу 404, тепер перевіряємо, що сервіс
     * викидає ItemNotFoundException, якщо локації не існує.
     */
    @Test
    @DisplayName("Should throw ItemNotFoundException when location does not exist")
    void shouldThrowExceptionWhenLocationDoesNotExist() {
        // Given
        String locationId = "non-existent-loc";
        when(locationRepository.locationExists(locationId, logger)).thenReturn(false);

        // When & Then
        ItemNotFoundException exception = assertThrows(ItemNotFoundException.class,
                () -> dishService.getSpecialityDishes(locationId, logger));

        assertEquals("Location not found", exception.getMessage());
        verify(locationRepository, times(1)).locationExists(locationId, logger);
        // Перевіряємо, що до запиту страв справа не дійшла
        verify(dishRepository, never()).getSpecialityDishes(anyString());
    }

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn404WhenLocationLookupFails
     * (і подібні тести на помилки з базою).
     * Підкореговано: Перевіряємо, що сервіс просто пропускає винятки вище по стеку, якщо падає репозиторій.
     */
    @Test
    @DisplayName("Should propagate exception if location verification fails")
    void shouldPropagateExceptionFromLocationRepository() {
        // Given
        String locationId = "loc-123";
        when(locationRepository.locationExists(locationId, logger))
                .thenThrow(new RuntimeException("DB Connection failed"));

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> dishService.getSpecialityDishes(locationId, logger));

        assertEquals("DB Connection failed", exception.getMessage());
        verify(dishRepository, never()).getSpecialityDishes(anyString());
    }
}