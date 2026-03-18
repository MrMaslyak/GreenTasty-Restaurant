package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.*;

/**
 * Repository for managing restaurant table assets and their seating capacities.
 * <p>
 * This class provides optimized data access for the restaurant's physical layout.
 * It leverages composite Global Secondary Indexes (GSIs) to allow for high-speed
 * lookups of available tables by location and minimum capacity, ensuring the
 * reservation system remains performant as the number of locations scales.
 * <p>
 * All operations target the DynamoDB table defined by the environment-specific
 * {@code TABLE_PREFIX} (e.g., "dev-Tables").
 */
public class TableRepository {

    private final DynamoDbClient dynamoDB;
    private final String TABLE_NAME;

    /**
     * Constructs a new TableRepository with injected dependencies.
     *
     * @param dynamoDB    The AWS DynamoDB client used to execute requests.
     * @param tablePrefix The environment prefix (e.g., "dev", "prod") used to
     * dynamically resolve the physical table name.
     */
    @Inject
    public TableRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_NAME = tablePrefix + "-Tables";
    }

    /**
     * Finds a specific restaurant table using the location ID and table number.
     * <p>
     * This method utilizes the {@code LocationTableNumberIndex} GSI. By using locationId
     * as the partition key and tableNumber as the sort key, the database performs a
     * precise lookup, eliminating the need for client-side filtering.
     *
     * @param locationId  The unique identifier of the restaurant location.
     * @param tableNumber The specific table number to search for.
     * @return An {@link Optional} containing the {@link RestaurantTable} if found,
     * otherwise an empty Optional.
     */
    public Optional<RestaurantTable> findByLocationAndNumber(String locationId, String tableNumber) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("Location-TableNumber-Index")
                .keyConditionExpression("locationId = :locationId AND tableNumber = :tableNumber")
                .projectionExpression("tableId, locationId, tableNumber, #cap, waiterId")
                .expressionAttributeNames(Map.of(
                        "#cap", "capacity"
                ))
                .expressionAttributeValues(Map.of(
                        ":locationId", AttributeValue.builder().s(locationId).build(),
                        ":tableNumber", AttributeValue.builder().n(tableNumber).build()
                ))
                .limit(1) // We only expect one unique table per location
                .build();

        QueryResponse response = dynamoDB.query(queryRequest);

        return response.items().stream()
                .findFirst()
                .map(this::mapToRestaurantTable);
    }

    /**
     * Retrieves a restaurant table by its unique ID.
     * <p>
     * This method performs a highly efficient GetItem lookup using the table's Primary Key.
     * It uses a ProjectionExpression to fetch only the necessary fields, minimizing
     * network overhead and memory consumption.
     *
     * @param tableId The unique identifier of the table.
     * @return An {@link Optional} containing the {@link RestaurantTable} if it exists,
     * otherwise an empty Optional.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the
     * AWS SDK encounters a service error.
     */
    public Optional<RestaurantTable> findById(String tableId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .projectionExpression("tableId, locationId, tableNumber, #cap, waiterId")
                .expressionAttributeNames(Map.of(
                        "#cap", "capacity"
                ))
                .build());

        if (!response.hasItem()) {
            return Optional.empty();
        }

        return Optional.of(mapToRestaurantTable(response.item()));
    }

    /**
     * Retrieves all restaurant tables that meet or exceed the specified minimum capacity.
     * <p>
     * This method utilizes the {@code ItemType-Capacity-Index} GSI. It handles the
     * reserved keyword "capacity" by using an Expression Attribute Name (#cap).
     *
     * @param minCapacity The minimum seating capacity required.
     * @return A {@link List} of {@link RestaurantTable} objects matching the criteria.
     */
    public List<RestaurantTable> findByCapacity(Integer minCapacity) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("ItemType-Capacity-Index")
                .keyConditionExpression("itemType = :type AND #cap >= :minCap")
                .projectionExpression("tableId, locationId, tableNumber, #cap, waiterId")
                .expressionAttributeNames(Map.of(
                        "#cap", "capacity"
                ))
                .expressionAttributeValues(Map.of(
                        ":type", AttributeValue.builder().s("TABLE").build(),
                        ":minCap", AttributeValue.builder().n(String.valueOf(minCapacity)).build()
                ))
                .build();

        QueryResponse response = dynamoDB.query(queryRequest);

        return response.items().stream()
                .map(this::mapToRestaurantTable)
                .toList();
    }

    /**
     * Retrieves all tables for a specific location, optionally filtered by minimum capacity.
     * <p>
     * This method utilizes the {@code locationId-capacity-index} GSI. By using locationId as
     * the partition key and capacity as the sort key, it performs a highly efficient
     * range query. It also handles the DynamoDB reserved word "capacity" using an
     * Expression Attribute Name mapping.
     *
     * @param locationId  The unique identifier of the restaurant location.
     * @param minCapacity The minimum capacity required. If null, returns all tables for the location.
     * @return A {@link List} of {@link RestaurantTable} objects matching the criteria.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK
     * encounters a service error.
     */
    public List<RestaurantTable> findByLocationIdAndCapacity(String locationId, Integer minCapacity) {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locId", AttributeValue.builder().s(locationId).build());

        Map<String, String> expressionNames = new HashMap<>();
        expressionNames.put("#cap", "capacity");

        String keyCondition = "locationId = :locId";

        if (minCapacity != null) {
            keyCondition += " AND #cap >= :guests";
            expressionValues.put(":guests", AttributeValue.builder().n(String.valueOf(minCapacity)).build());
        }

        QueryResponse response = dynamoDB.query(QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("locationId-capacity-index")
                .keyConditionExpression(keyCondition)
                .projectionExpression("tableId, locationId, tableNumber, #cap, waiterId")
                .expressionAttributeValues(expressionValues)
                .expressionAttributeNames(expressionNames)
                .build());

        return response.items().stream()
                .map(this::mapToRestaurantTable)
                .toList();
    }

    public List<RestaurantTable> findAll(Integer minCapacity) {
        ScanResponse response = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(TABLE_NAME)
                        .build()
        );

        return response.items().stream()
                .map(this::mapToRestaurantTable)
                .filter(table -> minCapacity == null
                        || table.capacity == null
                        || table.capacity >= minCapacity)
                .toList();
    }

    // единственное место где AttributeValue -> RestaurantTable
    private RestaurantTable mapToRestaurantTable(Map<String, AttributeValue> item) {
        return new RestaurantTable(
                DynamoDbAttributeHelper.getStringOrEmpty(item, "tableId"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "capacity"),
                DynamoDbAttributeHelper.getIntegerOrNull(item, "tableNumber"),
                DynamoDbAttributeHelper.getStringOrEmpty(item, "waiterId")
        );
    }

    public Integer findTableNumberById(String tableId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .build());

        if (!response.hasItem()) {
            return 0;
        }

        AttributeValue tableNumberAttr = response.item().get("tableNumber");

        return (tableNumberAttr != null && tableNumberAttr.n() != null)
                ? Integer.parseInt(tableNumberAttr.n())
                : 0;
    }

    public Integer findCapacityById(String tableId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .build());
        if (!response.hasItem()) {
            return 0;
        }
        AttributeValue capacityAttr = response.item().get("capacity");
        return (capacityAttr != null && capacityAttr.n() != null)
                ? Integer.parseInt(capacityAttr.n())
                : 0;
    }
}