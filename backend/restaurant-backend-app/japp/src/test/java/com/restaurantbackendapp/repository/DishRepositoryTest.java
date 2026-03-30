package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DishRepository Tests")
public class DishRepositoryTest {

    @Mock
    private DynamoDbClient dynamoDB;

    private DishRepository dishRepository;
    private static final String TABLE_PREFIX = "test-prefix";

    @BeforeEach
    void setUp() {
        dishRepository = new DishRepository(dynamoDB, TABLE_PREFIX);
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ getPopularDishes()
    // =========================================================================================

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldReturn200WithDishesSortedByOrderCount
     * Підкореговано: Замість ScanRequest тепер тестується QueryRequest, який використовується
     * у поточній версії репозиторію. Перевіряємо правильність мапінгу DTO.
     */
    @Test
    @DisplayName("Should return list of popular dishes when database has matches")
    void shouldReturnPopularDishes() {
        List<Map<String, AttributeValue>> items = List.of(
                createDishItem("dish-2", "Steak", "35.00", "500", "steak.jpg"),
                createDishItem("dish-3", "Salad", "8.00", "200", "salad.jpg")
        );

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(items).build());

        List<DishResponse> result = dishRepository.getPopularDishes(10, 2);

        assertEquals(2, result.size());

        // Перевірка ВСІХ полів для першої страви
        DishResponse firstDish = result.get(0);
        assertEquals("dish-2", firstDish.id());
        assertEquals("Steak", firstDish.name());
        assertEquals(35.0, firstDish.price());
        assertEquals(500, firstDish.weight());
        assertEquals("steak.jpg", firstDish.imageUrl());

        // Перевірка ВСІХ полів для другої страви
        DishResponse secondDish = result.get(1);
        assertEquals("dish-3", secondDish.id());
        assertEquals("Salad", secondDish.name());
        assertEquals(8.0, secondDish.price());
        assertEquals(200, secondDish.weight());
        assertEquals("salad.jpg", secondDish.imageUrl());
    }

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldReturn200WithEmptyListWhenNoDishesArePopular
     * Підкореговано: Перевірка повернення порожнього списку з репозиторію.
     */
    @Test
    @DisplayName("Should return empty list when no popular dishes are found")
    void shouldReturnEmptyListWhenNoPopularDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        List<DishResponse> result = dishRepository.getPopularDishes(10, 5);

        assertTrue(result.isEmpty());
    }

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldApplyPopularityThresholdFilter / shouldUseCorrectTableName
     * Підкореговано: Перевіряємо, чи правильно будується QueryRequest (індекс, таблиця, ліміт, напрямок).
     */
    @Test
    @DisplayName("Should build correct QueryRequest for popular dishes")
    void shouldUseCorrectQueryParametersForPopularDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        dishRepository.getPopularDishes(15, 4);

        verify(dynamoDB).query((QueryRequest) argThat((QueryRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems") &&
                        "ItemType-OrderCount-Index".equals(req.indexName()) &&
                        req.limit().equals(4) &&
                        req.keyConditionExpression().contains("itemType = :type") &&
                        Boolean.FALSE.equals(req.scanIndexForward()) // сортування за спаданням
        ));
    }

    /*
     * Перенесено з: GetPopularDishesHandlerTest.shouldReturn400WhenDynamoDbThrowsException
     * Підкореговано: Перевірка прокидання помилки БД вище.
     */
    @Test
    @DisplayName("Should throw exception when DynamoDB fails during popular dishes fetch")
    void shouldThrowExceptionWhenDynamoDbFailsForPopularDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenThrow(new RuntimeException("DynamoDB connection failed"));

        assertThrows(RuntimeException.class, () -> dishRepository.getPopularDishes(10, 5));
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ getSpecialityDishes()
    // =========================================================================================

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn200WithSpecialityDishesWhenLocationExists
     * Підкореговано: Перевіряємо мапінг і виклик Query (замість Scan).
     * Примітка: Логіка перевірки "Чи існує Location" тепер знаходиться у LocationRepository.
     */
    @Test
    @DisplayName("Should return list of speciality dishes for a specific location")
    void shouldReturnSpecialityDishes() {
        List<Map<String, AttributeValue>> items = List.of(
                createDishItem("dish-sp-1", "Lobster Thermidor", "45.50", "450", "dishes/lobster.jpg"),
                createDishItem("dish-sp-2", "Truffle Risotto", "38.00", "380", "dishes/risotto.jpg")
        );

        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(items).build());

        List<DishResponse> result = dishRepository.getSpecialityDishes("loc-123");

        assertEquals(2, result.size());

        // Перевірка ВСІХ полів для першої speciality страви
        DishResponse firstDish = result.get(0);
        assertEquals("dish-sp-1", firstDish.id());
        assertEquals("Lobster Thermidor", firstDish.name());
        assertEquals(45.5, firstDish.price());
        assertEquals(450, firstDish.weight());
        assertEquals("dishes/lobster.jpg", firstDish.imageUrl());

        // Перевірка ВСІХ полів для другої speciality страви
        DishResponse secondDish = result.get(1);
        assertEquals("dish-sp-2", secondDish.id());
        assertEquals("Truffle Risotto", secondDish.name());
        assertEquals(38.0, secondDish.price());
        assertEquals(380, secondDish.weight());
        assertEquals("dishes/risotto.jpg", secondDish.imageUrl());
    }

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn200WithEmptyArrayWhenLocationExistsButHasNoDishes
     */
    @Test
    @DisplayName("Should return empty list when no speciality dishes are found for the location")
    void shouldReturnEmptyListWhenNoSpecialityDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        List<DishResponse> result = dishRepository.getSpecialityDishes("loc-123");

        assertTrue(result.isEmpty());
    }

    /*
     * Створено для перевірки правильності параметрів (аналогічно як і для популярних страв)
     */
    @Test
    @DisplayName("Should build correct QueryRequest for speciality dishes")
    void shouldUseCorrectQueryParametersForSpecialityDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(Collections.emptyList()).build());

        dishRepository.getSpecialityDishes("loc-123");

        verify(dynamoDB).query((QueryRequest) argThat((QueryRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems") &&
                        "Location-Index".equals(req.indexName()) &&
                        req.keyConditionExpression().contains("locationId = :locationId") &&
                        req.filterExpression().contains("#special = :isSpecial")
        ));
    }

    /*
     * Перенесено з: GetSpecialityDishesHandlerTest.shouldReturn400WhenMenuScanFails
     */
    @Test
    @DisplayName("Should throw exception when DynamoDB fails during speciality dishes fetch")
    void shouldThrowExceptionWhenDynamoDbFailsForSpecialityDishes() {
        when(dynamoDB.query(any(QueryRequest.class)))
                .thenThrow(new RuntimeException("Menu scan failed"));

        assertThrows(RuntimeException.class, () -> dishRepository.getSpecialityDishes("loc-123"));
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ findAllSummary()
    // =========================================================================================

    @Test
    @DisplayName("Should return all dishes when category is null")
    void shouldReturnAllDishesWhenCategoryIsNull() {
        List<Map<String, AttributeValue>> items = List.of(
                createDishItem("dish-1", "Pizza", "15.00", "400", "pizza.jpg"),
                createDishItem("dish-2", "Soup", "5.00", "300", "soup.jpg")
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        List<MenuItemsResponse> result = dishRepository.findAllSummary(null);

        assertEquals(2, result.size());

        verify(dynamoDB).scan(argThat((ScanRequest req) ->
                req.filterExpression() == null &&
                        !req.hasExpressionAttributeValues()
        ));
    }

    @Test
    @DisplayName("Should return all dishes when category is empty string")
    void shouldReturnAllDishesWhenCategoryIsEmpty() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(Collections.emptyList()).build());

        dishRepository.findAllSummary("");

        // Verify no filter expression was added
        verify(dynamoDB).scan((ScanRequest) argThat((ScanRequest req) ->
                req.filterExpression() == null &&
                        !req.hasExpressionAttributeValues()
        ));
    }

    @Test
    @DisplayName("Should apply category filter to ScanRequest when category is provided")
    void shouldApplyCategoryFilterWhenCategoryIsProvided() {
        List<Map<String, AttributeValue>> items = List.of(
                createDishItem("dish-1", "Cake", "10.00", "150", "cake.jpg")
        );

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(items).build());

        List<MenuItemsResponse> result = dishRepository.findAllSummary("DESSERT");

        assertEquals(1, result.size());

        // Verify filter expression was added correctly
        verify(dynamoDB).scan((ScanRequest) argThat((ScanRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems") &&
                        "category = :category".equals(req.filterExpression()) &&
                        "DESSERT".equals(req.expressionAttributeValues().get(":category").s())
        ));
    }

    // =========================================================================================
    // ТЕСТИ ДЛЯ МЕТОДУ findById()
    // =========================================================================================

    @Test
    @DisplayName("Should return detailed dish response when dish exists")
    void shouldReturnDetailedDishWhenFound() {
        Map<String, AttributeValue> item = createDishItem("dish-123", "Burger", "12.50", "350", "burger.jpg");
        item.put("description", AttributeValue.builder().s("Tasty burger").build());
        item.put("category", AttributeValue.builder().s("MAIN_COURSE").build());

        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder()
                        .item(item)
                        .build());

        Optional<DishDetailedResponse> result = dishRepository.findById("dish-123");

        assertTrue(result.isPresent());

        DishDetailedResponse dish = result.get();
        assertEquals("dish-123", dish.id());
        assertEquals("Burger", dish.name());

        verify(dynamoDB).getItem(argThat((GetItemRequest req) ->
                req.tableName().equals(TABLE_PREFIX + "-MenuItems") &&
                        "dish-123".equals(req.key().get("dishId").s())
        ));
    }

    @Test
    @DisplayName("Should return empty optional when dish is not found")
    void shouldReturnEmptyWhenDishNotFound() {
        when(dynamoDB.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        Optional<DishDetailedResponse> result = dishRepository.findById("nonexistent-dish");

        assertTrue(result.isEmpty());
    }

    // =========================================================================================
    // ХЕЛПЕР ДЛЯ ТЕСТІВ
    // =========================================================================================

    private Map<String, AttributeValue> createDishItem(String dishId, String name, String price,
                                                       String weight, String dishUrl) {
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("dishId", AttributeValue.builder().s(dishId).build());
        item.put("name", AttributeValue.builder().s(name).build());
        item.put("price", AttributeValue.builder().n(price).build());
        item.put("weight", AttributeValue.builder().n(weight).build());
        item.put("dishUrl", AttributeValue.builder().s(dishUrl).build());
        return item;
    }
}