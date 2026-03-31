package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.menu.GetDishByIdHandler;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.service.MenuService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GetDishByIdHandlerTest {

    private GetDishByIdHandler handler;
    private ObjectMapper objectMapper;

    @Mock
    private MenuService menuService;

    @Mock
    private Context context;

    private APIGatewayProxyRequestEvent request;

    @BeforeEach
    void setUp() {
        // Using a real ObjectMapper to properly test JSON serialization.
        objectMapper = new ObjectMapper();
        // Disabling this feature ensures that if DishDetailedResponse is an empty mock, Jackson won't crash
        objectMapper.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);

        handler = new GetDishByIdHandler(objectMapper, menuService);
        request = new APIGatewayProxyRequestEvent();
    }

    @Test
    @DisplayName("method() should return GET")
    void method_ShouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("path() should return /main/menu/{id}")
    void path_ShouldReturnPath() {
        assertEquals("/main/menu/{id}", handler.path());
    }

    @Test
    @DisplayName("Should return 200 OK and dish details when valid ID is provided")
    void handle_ShouldReturn200_WithValidId() throws ItemNotFoundException {
        // Arrange
        Map<String, String> pathParams = Map.of("id", "d-12345");
        DishDetailedResponse mockDishResponse = mock(DishDetailedResponse.class);

        when(menuService.getDishById("d-12345")).thenReturn(mockDishResponse);

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        // Assert
        assertEquals(200, response.getStatusCode());
        verify(menuService, times(1)).getDishById("d-12345");
    }

    @Test
    @DisplayName("Should return 400 Bad Request when pathParams is null")
    void handle_ShouldReturn400_WhenPathParamsIsNull() throws ItemNotFoundException {
        // Arrange
        // Mocking the service to throw an exception when it receives a null ID,
        // mimicking your service layer's validation.
        when(menuService.getDishById(null)).thenThrow(new IllegalArgumentException("Dish ID cannot be null"));

        // Act
        // Passing null for pathParams specifically tests line 42: pathParams != null ? ...
        APIGatewayProxyResponseEvent response = handler.handle(request, context, null);

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Dish ID cannot be null"));
        verify(menuService, times(1)).getDishById(null);
    }

    @Test
    @DisplayName("Should return 400 Bad Request when service throws IllegalArgumentException")
    void handle_ShouldReturn400_OnIllegalArgumentException() throws ItemNotFoundException {
        // Arrange
        Map<String, String> pathParams = Map.of("id", "invalid-id-format");

        when(menuService.getDishById("invalid-id-format"))
                .thenThrow(new IllegalArgumentException("Invalid ID format provided"));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        // Assert
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Invalid ID format provided"));
        verify(menuService, times(1)).getDishById("invalid-id-format");
    }

    @Test
    @DisplayName("Should return 404 Not Found when service throws ItemNotFoundException")
    void handle_ShouldReturn404_OnItemNotFoundException() throws ItemNotFoundException {
        // Arrange
        Map<String, String> pathParams = Map.of("id", "d-99999");

        when(menuService.getDishById("d-99999"))
                .thenThrow(new ItemNotFoundException("Dish not found in the database"));

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, pathParams);

        // Assert
        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Dish not found in the database"));
        verify(menuService, times(1)).getDishById("d-99999");
    }
}
