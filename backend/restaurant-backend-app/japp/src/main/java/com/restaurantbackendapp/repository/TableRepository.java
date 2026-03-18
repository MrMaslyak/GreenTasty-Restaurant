package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.RestaurantTable;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.*;

public class TableRepository {

    private final DynamoDbClient dynamoDB;
    private final String TABLE_NAME;

    @Inject
    public TableRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_NAME = tablePrefix + "-Tables";
    }

    // from CreateReservationHandler.getTable()
    public Optional<RestaurantTable> findByLocationAndNumber(String locationId, String tableNumber) {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locationId", AttributeValue.builder().s(locationId).build());
        expressionValues.put(":tableNumber", AttributeValue.builder().n(tableNumber).build());

        QueryResponse response = dynamoDB.query(QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("tableNumber-index")
                .keyConditionExpression("tableNumber = :tableNumber")
                .filterExpression("locationId = :locationId")
                .expressionAttributeValues(expressionValues)
                .build());

        List<Map<String, AttributeValue>> items = response.items();
        if (items == null || items.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(mapToRestaurantTable(items.get(0)));
    }

    // from UpdateReservationHandler.getTable()
    public Optional<RestaurantTable> findById(String tableId) {
        GetItemResponse response = dynamoDB.getItem(GetItemRequest.builder()
                .tableName(TABLE_NAME)
                .key(Map.of("tableId", AttributeValue.builder().s(tableId).build()))
                .build());

        if (!response.hasItem()) {
            return Optional.empty();
        }

        return Optional.of(mapToRestaurantTable(response.item()));
    }

    // from GetAvailableTablesHandler.getAllTables()
    public List<RestaurantTable> findAll(Integer minCapacity) {
        ScanResponse scanResponse = dynamoDB.scan(
                ScanRequest.builder()
                        .tableName(TABLE_NAME)
                        .build()
        );

        List<RestaurantTable> tables = new ArrayList<>();
        for (var item : scanResponse.items()) {
            RestaurantTable table = mapToRestaurantTable(item);

            if (minCapacity != null && table.capacity != null && table.capacity < minCapacity) {
                continue;
            }

            tables.add(table);
        }

        return tables;
    }

    // from GetAvailableTablesHandler.getTablesByLocationDateAndCapacity()
    public List<RestaurantTable> findByLocationId(String locationId, Integer minCapacity) {
        Map<String, AttributeValue> expressionValues = new HashMap<>();
        expressionValues.put(":locId", AttributeValue.builder().s(locationId).build());

        String keyCondition = "locationId = :locId";
        Map<String, String> expressionNames = new HashMap<>();

        if (minCapacity != null) {
            keyCondition += " AND #cap >= :guests";
            expressionValues.put(":guests", AttributeValue.builder().n(String.valueOf(minCapacity)).build());
            expressionNames.put("#cap", "capacity");
        }

        QueryResponse response = dynamoDB.query(QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("locationId-capacity-index")
                .keyConditionExpression(keyCondition)
                .expressionAttributeValues(expressionValues)
                .expressionAttributeNames(expressionNames.isEmpty() ? null : expressionNames)
                .build());

        List<RestaurantTable> tables = new ArrayList<>();
        for (var item : response.items()) {
            tables.add(mapToRestaurantTable(item));
        }

        return tables;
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