package com.restaurantbackendapp.service;

import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import com.restaurantbackendapp.repository.DishRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private DishRepository dishRepository;

    @Mock
    private S3Service s3Service;

    private MenuService menuService;

    @BeforeEach
    void setUp() {
        menuService = new MenuService(dishRepository, s3Service);
    }

    // --- getDishById Tests ---

    @Test
    void getDishByIdShouldReturnDishWhenExists() throws ItemNotFoundException {
        DishDetailedResponse mockDish = mock(DishDetailedResponse.class);
        when(dishRepository.findById("dish-1")).thenReturn(Optional.of(mockDish));

        DishDetailedResponse result = menuService.getDishById("dish-1");

        assertNotNull(result);
        assertEquals(mockDish, result);
    }

    @Test
    void getDishByIdShouldThrowExceptionWhenNotFound() {
        when(dishRepository.findById("unknown")).thenReturn(Optional.empty());

        assertThrows(ItemNotFoundException.class, () -> menuService.getDishById("unknown"));
    }

    // --- getMenu Tests (Filtering & Validation) ---

    @Test
    void getMenuShouldValidateDishTypeAndThrowExceptionIfInvalid() {
        assertThrows(IllegalArgumentException.class, () ->
                menuService.getMenu("INVALID_TYPE", null));

        verifyNoInteractions(dishRepository);
    }

    @Test
    void getMenuShouldCallRepositoryWithCorrectType() {
        menuService.getMenu("MAIN_COURSE", null);

        verify(dishRepository).findAllSummary("MAIN_COURSE");
    }

    // --- Sorting Logic Tests ---

    @Test
    void getMenuShouldSortByPriceDescending() {
        List<MenuItemsResponse> mockDishes = Arrays.asList(
                createMenuItem("Cheap", 10.0, 5, 100),
                createMenuItem("Expensive", 50.0, 2, 500)
        );
        when(dishRepository.findAllSummary(any())).thenReturn(mockDishes);

        List<MenuItemsResponse> result = menuService.getMenu(null, "price,desc");

        assertEquals("Expensive", result.get(0).name());
        assertEquals("Cheap", result.get(1).name());
    }

    @Test
    void getMenuShouldSortByPopularityAscending() {
        List<MenuItemsResponse> mockDishes = Arrays.asList(
                createMenuItem("Popular", 20.0, 100, 300),
                createMenuItem("Rare", 25.0, 5, 300)
        );
        when(dishRepository.findAllSummary(any())).thenReturn(mockDishes);

        List<MenuItemsResponse> result = menuService.getMenu(null, "popularity,asc");

        assertEquals("Rare", result.get(0).name());
        assertEquals("Popular", result.get(1).name());
    }

    @Test
    void getMenuShouldSortByCaloriesDescending() {
        List<MenuItemsResponse> mockDishes = Arrays.asList(
                createMenuItem("Light", 15.0, 10, 200),
                createMenuItem("Heavy", 20.0, 10, 800)
        );
        when(dishRepository.findAllSummary(any())).thenReturn(mockDishes);

        List<MenuItemsResponse> result = menuService.getMenu(null, "calories,desc");

        assertEquals("Heavy", result.get(0).name());
        assertEquals("Light", result.get(1).name());
    }

    // --- getStaticMenu Tests ---

    @Test
    void getStaticMenuShouldGeneratePdfAndUploadToS3() {
        when(dishRepository.findAllSummary(null)).thenReturn(List.of());
        when(s3Service.uploadPdf(anyString(), any(byte[].class))).thenReturn("https://s3.url/menu.pdf");

        String url = menuService.getStaticMenu();

        assertEquals("https://s3.url/menu.pdf", url);
        verify(s3Service).uploadPdf(eq("static/menu.pdf"), any(byte[].class));
    }

    // --- Helper ---

    private MenuItemsResponse createMenuItem(String name, double price, int orderCount, int calories) {
        return new MenuItemsResponse(
                "id-123",
                name,
                price,
                300,
                "url",
                false,
                calories,
                orderCount
        );
    }
}
