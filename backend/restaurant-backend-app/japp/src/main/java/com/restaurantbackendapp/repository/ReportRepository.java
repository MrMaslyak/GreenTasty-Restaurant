package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.ReportMapper;
import com.restaurantbackendapp.model.Report;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import javax.inject.Inject;
import java.util.Map;

public class ReportRepository {

    private static final String TABLE_NAME = "Reports";

    private final DynamoDbClient dynamoDb;
    private final String tableFullName;

    @Inject
    public ReportRepository(DynamoDbClient dynamoDb, @TablePrefix String tablePrefix) {
        this.dynamoDb = dynamoDb;
        this.tableFullName = tablePrefix + "-" + TABLE_NAME;
    }

    public void save(Report report) {
        dynamoDb.putItem(PutItemRequest.builder()
                .tableName(tableFullName)
                .item(ReportMapper.toAttributeValue(report))
                .expressionAttributeNames(Map.of("#ts", "timestamp"))
                .build());
    }
}

