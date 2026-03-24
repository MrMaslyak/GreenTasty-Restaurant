package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import javax.inject.Inject;

import com.restaurantbackendapp.mapper.DishDetailedResponseMapper;
import com.restaurantbackendapp.mapper.DishResponseMapper;
import com.restaurantbackendapp.mapper.MenuItemsResponseMapper;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.response.dish.DishDetailedResponse;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.model.response.dish.MenuItemsResponse;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Repository for managing Dish entities within the MenuItems DynamoDB table.
 * Handles data access operations related to menu items, utilizing environment-specific table prefixes.
 */
public class DishRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    /**
     * Constructs a new DishRepository.
     *
     * @param dynamoDB    The AWS DynamoDB client used to execute requests.
     * @param tablePrefix The environment-specific prefix for the DynamoDB table (e.g., "dev", "prod").
     */
    @Inject
    public DishRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
    }

    /**
     * Retrieves a list of the most popular dishes based on their order count.
     * <p>
     * This method performs a highly efficient lookup by querying the {@code ItemType-OrderCount-Index}
     * Global Secondary Index (GSI). It targets the static partition key ({@code itemType = "DISH"})
     * and uses the database to filter and sort the results descending by {@code orderCount},
     * eliminating the need for in-memory sorting.
     * <p>
     * A ProjectionExpression is used to ensure only the necessary fields for the
     * {@link DishResponse} are retrieved from the database.
     *
     * @param threshold The minimum number of orders a dish must have to be considered "popular".
     * @param limit     The maximum number of dishes to return in the result set.
     * @return A {@link List} of {@link DishResponse} objects, sorted in descending order by popularity.
     * Returns an empty list if no dishes meet the threshold.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK encounters a service or network error.
     */
    public List<DishResponse> getPopularDishes(int threshold, int limit) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems")
                .indexName("ItemType-OrderCount-Index")
                .keyConditionExpression("itemType = :type AND orderCount >= :threshold")
                .projectionExpression("dishId, #n, price, weight, dishUrl")
                .expressionAttributeNames(Map.of("#n", "name"))
                .scanIndexForward(false)
                .limit(limit)
                .expressionAttributeValues(Map.of(
                        ":type", AttributeValue.builder().s("DISH").build(),
                        ":threshold", AttributeValue.builder().n(String.valueOf(threshold)).build()
                ))
                .build();

        QueryResponse queryResponse = dynamoDB.query(queryRequest);

        return queryResponse.items().stream()
                .map(DishResponseMapper::fromAttributeValue)
                .toList();
    }

    /**
     * Retrieves a list of speciality dishes available at a specific restaurant location.
     * <p>
     * This method performs an efficient lookup using the {@code Location-Index} Global Secondary
     * Index (GSI). It uses the {@code locationId} as the partition key to isolate the search to a
     * single restaurant, and then applies a filter expression ({@code isSpecial = true}) to return
     * only the highlighted dishes.
     * <p>
     * A ProjectionExpression is used to ensure only the necessary fields for the
     * {@link DishResponse} are retrieved from the database.
     *
     * @param locationId The unique identifier of the restaurant location to query.
     * @return A {@link List} of {@link DishResponse} objects. Returns an empty list if no
     * special dishes are found.
     */
    public List<DishResponse> getSpecialityDishes(String locationId) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems")
                .indexName("Location-Index")
                .keyConditionExpression("locationId = :locationId")
                .filterExpression("#special = :isSpecial")
                .projectionExpression("dishId, #n, price, weight, dishUrl")
                .expressionAttributeNames(Map.of(
                        "#special", "isSpecial",
                        "#n", "name"
                ))
                .expressionAttributeValues(Map.of(
                        ":locationId", DynamoDbMapper.str(locationId),
                        ":isSpecial", DynamoDbMapper.bool(true)
                ))
                .build();

        QueryResponse queryResponse = dynamoDB.query(queryRequest);

        return queryResponse.items().stream()
                .map(DishResponseMapper::fromAttributeValue)
                .toList();
    }

    /**
     * Retrieves all dishes from the menu, optionally filtered by dish type.
     *
     * @param category Optional filter by dish type (APPETIZER, MAIN_COURSE, DESSERT).
     *                 If null — returns all dishes.
     * @return A list of all matching dishes.
     */
    public List<MenuItemsResponse> findAllSummary(String category) {
        ScanRequest.Builder builder = ScanRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems");

        if (category != null && !category.isEmpty()) {
            builder.filterExpression("category = :category")  //dishType
                    .expressionAttributeValues(Map.of(
                            ":category", AttributeValue.builder().s(category).build()
                    ));
        }

        ScanResponse response = dynamoDB.scan(builder.build());

        return response.items().stream()
                .map(MenuItemsResponseMapper::fromAttributeValue)
                .toList();
    }

    /**
     * Retrieves a single dish by its unique identifier.
     *
     * @param dishId The unique identifier of the dish.
     * @return An Optional containing the dish if found, or empty if not.
     */
    public Optional<DishDetailedResponse> findById(String dishId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems")
                .key(Map.of("dishId", AttributeValue.builder().s(dishId).build()))
                .build());

        if (!response.hasItem()) {
            return Optional.empty();
        }

        return Optional.of(DishDetailedResponseMapper.fromAttributeValue(response.item()));
    }
}
