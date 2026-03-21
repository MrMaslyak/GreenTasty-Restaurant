package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetPopularDishesHandler;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.service.DishService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetPopularDishesHandler Unit Tests")
class GetPopularDishesHandlerTest {

    @Mock
    private DishService dishService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger lambdaLogger;

    private ObjectMapper objectMapper;
    private GetPopularDishesHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
        objectMapper = new ObjectMapper();
        handler = new GetPopularDishesHandler(objectMapper, dishService);
    }

    // ===== HAPPY PATH =====

    @Test
    @DisplayName("Should return 200 with popular dishes from service and map ALL fields correctly")
    void shouldReturn200WithDishes() throws IOException {
        // ПІДКОРЕГОВАНО: Використовуємо правильний конструктор на 5 параметрів
        List<DishResponse> mockDishes = Arrays.asList(
                new DishResponse("dish-2", "Steak", 35.0, 500, "steak.jpg"),
                new DishResponse("dish-3", "Salad", 8.0, 200, "salad.jpg")
        );
        when(dishService.getPopularDishes()).thenReturn(mockDishes);

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());

        assertEquals(2, dishes.length);

        // НОВИЙ КОД: Перевірка абсолютно всіх параметрів першої страви
        DishResponse firstDish = dishes[0];
        assertEquals("dish-2", firstDish.id());
        assertEquals("Steak", firstDish.name());
        assertEquals(35.0, firstDish.price());
        assertEquals(500, firstDish.weight());
        assertEquals("steak.jpg", firstDish.imageUrl());

        // НОВИЙ КОД: Перевірка абсолютно всіх параметрів другої страви
        DishResponse secondDish = dishes[1];
        assertEquals("dish-3", secondDish.id());
        assertEquals("Salad", secondDish.name());
        assertEquals(8.0, secondDish.price());
        assertEquals(200, secondDish.weight());
        assertEquals("salad.jpg", secondDish.imageUrl());
    }

    @Test
    @DisplayName("Should return 200 with empty list when service returns empty list")
    void shouldReturn200WithEmptyListWhenNoDishesArePopular() throws IOException {
        when(dishService.getPopularDishes()).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseResponse(response.getBody());
        assertEquals(0, dishes.length);
    }

    // ===== ERROR HANDLING =====

    @Test
    @DisplayName("Should propagate exception when service throws exception")
    void shouldPropagateExceptionWhenServiceThrowsException() {
        when(dishService.getPopularDishes()).thenThrow(new RuntimeException("Service unavailable"));

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>()));

        assertEquals("Service unavailable", exception.getMessage());
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        when(dishService.getPopularDishes()).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, new HashMap<>());

        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Handler should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/dishes/popular", handler.path());
    }

    // ===== HELPERS =====
    private DishResponse[] parseResponse(String body) {
        try {
            Map<String, DishResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, DishResponse[]>>() {}
            );
            return responseMap.get("dishes");
        } catch (IOException e) {
            fail("Failed to parse response: " + e.getMessage());
            return new DishResponse[0];
        }
    }
}