package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.menu.GetMenuHandler;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import com.restaurantbackendapp.service.MenuService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetMenuHandlerTest {

    private GetMenuHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private MenuService menuService;

    @Mock
    private Context context;

    private APIGatewayProxyRequestEvent request;

    @BeforeEach
    void setUp() {
        // Using a real ObjectMapper to properly test the JSON serialization in createSimpleResponse
        objectMapper = new ObjectMapper();
        handler = new GetMenuHandler(objectMapper, menuService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /main/menu")
    void path_ShouldReturnPath() {
        assertEquals("/main/menu", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and list of dishes when query parameters are provided")
    void handle_ShouldReturn200_WithQueryParameters() {
        // Arrange
        request.setQueryStringParameters(Map.of(
                "dishType", "DESSERT",
                "sort", "price_asc"
        ));

        // Create a dummy response object using the record's constructor
        MenuItemsResponse dummyDish = new MenuItemsResponse(
                "d-123",                      // id
                "Chocolate Cake",             // name
                6.99,                         // price
                200,                          // weight
                "https://s3.bucket/cake.jpg", // imageUrl
                false,                        // isOnStop
                450,                          // calories (Ignored in JSON output)
                50                            // orderCount (Ignored in JSON output)
        );
        List<MenuItemsResponse> expectedDishes = List.of(dummyDish);

        when(menuService.getMenu("DESSERT", "price_asc")).thenReturn(expectedDishes);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        // Assert
        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("dishes"));
        assertTrue(response.getBody().contains("Chocolate Cake")); // Bonus: verifies serialization worked
        verify(menuService, times(1)).getMenu("DESSERT", "price_asc");
    }

    @Test
    @DisplayName("Should return 200 OK and list of dishes when no query parameters are provided")
    void handle_ShouldReturn200_WithoutQueryParameters() {
        // Arrange
        request.setQueryStringParameters(null); // Simulating an API call with no query string

        List<MenuItemsResponse> expectedDishes = List.of();
        when(menuService.getMenu(null, null)).thenReturn(expectedDishes);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        // Assert
        assertEquals(200, response.getStatusCode());
        assertTrue(response.getBody().contains("dishes"));
        verify(menuService, times(1)).getMenu(null, null);
    }

    @Test
    @DisplayName("Should return 400 Bad Request when MenuService throws IllegalArgumentException")
    void handle_ShouldReturn400_OnIllegalArgumentException() {
        // Arrange
        request.setQueryStringParameters(Map.of(
                "dishType", "INVALID_TYPE"
        ));

        when(menuService.getMenu("INVALID_TYPE", null))
                .thenThrow(new IllegalArgumentException("Invalid dishType provided"));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid dishType provided"));
        verify(menuService, times(1)).getMenu("INVALID_TYPE", null);
    }
}
