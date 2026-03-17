package com.restaurantbackendapp.repository;

import com.restaurantbackendapp.di.annotation.TablePrefix;
import javax.inject.Inject;
import com.restaurantbackendapp.mapper.DishResponseMapper;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DishRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final S3Service s3Service;

    @Inject
    public DishRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix, S3Service s3Service) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
        this.s3Service = s3Service;
    }

    /**
     * Extracted from GetPopularDishesHandler.
     * Use this to fetch and sort the most popular dishes based on their order count.
     */
    public List<DishResponse> getPopularDishes(int threshold, int limit) {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems")
                .filterExpression("orderCount >= :threshold")
                .expressionAttributeValues(Map.of(
                        ":threshold", AttributeValue.builder().n(String.valueOf(threshold)).build()
                ))
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        return scanResponse.items().stream()
                .sorted((a, b) -> {
                    Integer countA = DynamoDbAttributeHelper.getIntegerOrNull(a, "orderCount");
                    Integer countB = DynamoDbAttributeHelper.getIntegerOrNull(b, "orderCount");
                    int ca = countA != null ? countA : 0;
                    int cb = countB != null ? countB : 0;
                    return Integer.compare(cb, ca); // descending
                })
                .limit(limit)
                .map(item -> DishResponseMapper.fromAttributeValue(item, s3Service))
                .toList();
    }
    /**
     * Extracted from GetSpecialityDishesHandler.
     * Use this to fetch dishes marked as 'special' for a specific location.
     */
    public List<DishResponse> getSpecialityDishes(String locationId) {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(TABLE_PREFIX + "-MenuItems")
                .filterExpression("locationId = :locationId AND #special = :isSpecial")
                .expressionAttributeNames(Map.of("#special", "isSpecial"))
                .expressionAttributeValues(Map.of(
                        ":locationId", DynamoDbMapper.str(locationId),
                        ":isSpecial", DynamoDbMapper.bool(true)
                ))
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        List<DishResponse> dishes = new ArrayList<>();
        for (var item : scanResponse.items()) {
            dishes.add(DishResponseMapper.fromAttributeValue(item, s3Service));
        }
        return dishes;
    }
}
