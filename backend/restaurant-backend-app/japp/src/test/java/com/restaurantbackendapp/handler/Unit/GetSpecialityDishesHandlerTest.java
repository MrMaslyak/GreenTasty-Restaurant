package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.exception.ItemNotFoundException;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.service.DishService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("GetSpecialityDishesHandler Tests")
class GetSpecialityDishesHandlerTest {

    private static final String TEST_LOCATION_ID = "location123";

    @Mock
    private DishService dishService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private GetSpecialityDishesHandler handler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        objectMapper = new ObjectMapper();
        handler = new GetSpecialityDishesHandler(objectMapper, dishService);
    }

    // ===== SUCCESS CASES =====

    @Test
    @DisplayName("Should return 200 with speciality dishes and map ALL fields correctly")
    void shouldReturn200WithSpecialityDishes() throws Exception {
        List<DishResponse> mockDishes = List.of(
                new DishResponse("dish-sp-1", "Lobster Thermidor", 45.5, 450, "dishes/lobster.jpg"),
                new DishResponse("dish-sp-2", "Truffle Risotto", 38.0, 380, "dishes/risotto.jpg")
        );
        when(dishService.getSpecialityDishes(eq(TEST_LOCATION_ID), any())).thenReturn(mockDishes);

        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseDishesResponse(response.getBody());
        assertEquals(2, dishes.length);

        // НОВИЙ КОД: Перевірка абсолютно всіх параметрів першої speciality страви
        DishResponse firstDish = dishes[0];
        assertEquals("dish-sp-1", firstDish.id());
        assertEquals("Lobster Thermidor", firstDish.name());
        assertEquals(45.5, firstDish.price());
        assertEquals(450, firstDish.weight());
        assertEquals("dishes/lobster.jpg", firstDish.imageUrl());

        DishResponse secondDish = dishes[1];
        assertEquals("dish-sp-2", secondDish.id());
        assertEquals("Truffle Risotto", secondDish.name());
        assertEquals(38.0, secondDish.price());
        assertEquals(380, secondDish.weight());
        assertEquals("dishes/risotto.jpg", secondDish.imageUrl());
    }

    @Test
    @DisplayName("Should return 200 with empty array when service returns no dishes")
    void shouldReturn200WithEmptyArray() throws ItemNotFoundException {
        when(dishService.getSpecialityDishes(eq(TEST_LOCATION_ID), any())).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = parseDishesResponse(response.getBody());
        assertEquals(0, dishes.length);
    }

    // ===== ERROR CASES =====

    @Test
    @DisplayName("Should return 404 when service throws ItemNotFoundException")
    void shouldReturn404WhenLocationDoesNotExist() throws ItemNotFoundException {
        when(dishService.getSpecialityDishes(eq("non-existent"), any()))
                .thenThrow(new ItemNotFoundException("Location not found"));

        APIGatewayProxyResponseEvent response = handleRequest("non-existent");

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));
    }

    @Test
    @DisplayName("Should propagate generic exceptions from service")
    void shouldPropagateExceptionWhenServiceFails() throws ItemNotFoundException {
        when(dishService.getSpecialityDishes(eq(TEST_LOCATION_ID), any()))
                .thenThrow(new RuntimeException("Menu scan failed"));

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> handleRequest(TEST_LOCATION_ID));

        assertEquals("Menu scan failed", exception.getMessage());
    }

    // ===== RESPONSE VALIDATION =====

    @Test
    @DisplayName("Should include CORS headers in all responses")
    void shouldIncludeCorsHeadersInAllResponses() throws ItemNotFoundException {
        // Success case
        when(dishService.getSpecialityDishes(eq(TEST_LOCATION_ID), any())).thenReturn(Collections.emptyList());
        APIGatewayProxyResponseEvent successResponse = handleRequest(TEST_LOCATION_ID);
        assertCorsHeaders(successResponse);

        // Error case (404)
        when(dishService.getSpecialityDishes(eq("missing"), any())).thenThrow(new ItemNotFoundException("boom"));
        APIGatewayProxyResponseEvent errorResponse = handleRequest("missing");
        assertCorsHeaders(errorResponse);
    }

    @Test
    @DisplayName("Should return valid JSON content type")
    void shouldReturnJsonContentType() throws ItemNotFoundException {
        when(dishService.getSpecialityDishes(eq(TEST_LOCATION_ID), any())).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handleRequest(TEST_LOCATION_ID);

        assertEquals("application/json", response.getHeaders().get("Content-Type"));
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Handler should have GET method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Handler should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/{id}/speciality-dishes", handler.path());
    }

    // ===== HELPER METHODS =====

    private static Map<String, String> pathParams(String id) {
        return Map.of("id", id);
    }

    private APIGatewayProxyResponseEvent handleRequest(String locationId) {
        return handler.handle(new APIGatewayProxyRequestEvent(), context, pathParams(locationId));
    }

    private DishResponse[] parseDishesResponse(String body) {
        try {
            Map<String, DishResponse[]> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, DishResponse[]>>() {}
            );
            return responseMap.get("dishes");
        } catch (Exception e) {
            fail("Failed to parse dishes response: " + e.getMessage());
            return new DishResponse[0];
        }
    }

    private void assertCorsHeaders(APIGatewayProxyResponseEvent response) {
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Methods"));
    }
}