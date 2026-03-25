package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class OrderRepository {

    private final DynamoDbClient dynamoDB;
    private final String TABLE_NAME;

    public OrderRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {

        this.dynamoDB = dynamoDB;
        this.TABLE_NAME = tablePrefix + "-Orders";
    }

    public List<Double> getOrderTotalsByReservationId(String reservationId) {
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .indexName("reservationId-index")
                .keyConditionExpression("reservationId = :resId")
                .expressionAttributeValues(Map.of(
                        ":resId", AttributeValue.builder().s(reservationId).build()
                ))
                .projectionExpression("totalPrice")
                .build();

        QueryResponse response = dynamoDB.query(queryRequest);

        return response.items().stream()
                .map(item -> DynamoDbAttributeHelper.getDoubleOrNull(item, "totalPrice"))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

}
