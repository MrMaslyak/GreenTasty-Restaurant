package com.restaurantbackendapp.repository;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import javax.inject.Inject;
import java.util.List;
import java.util.Map;

/**
 * Repository for managing Location entities within the DynamoDB Locations table.
 * <p>
 * This class provides high-performance data access for restaurant branch information.
 * It utilizes the AWS Java SDK v2 to perform optimized lookups, including full table
 * scans for directory listings and targeted GetItem requests for specific branch details.
 * <p>
 * All table names are dynamically constructed using the injected {@code TABLE_PREFIX}
 * to ensure environment isolation (e.g., "dev-Locations" vs "prod-Locations").
 */
public class LocationRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final String LOCATIONS_TABLE_NAME;

    /**
     * Constructs a new LocationRepository.
     *
     * @param dynamoDB    The AWS DynamoDB client used to execute database operations.
     * @param tablePrefix The environment-specific prefix (e.g., "dev", "prod") used
     * to build the physical DynamoDB table names.
     */
    @Inject
    public LocationRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
        this.LOCATIONS_TABLE_NAME = TABLE_PREFIX + "-Locations";
    }

    /**
     * Retrieves a full list of all restaurant locations with their complete details.
     * <p>
     * Note: This method intentionally uses a full table Scan operation. Because the API endpoint
     * requires the entire dataset of locations, a Scan is the correct and most efficient approach.
     * It maps the raw DynamoDB items, including associated S3 image URLs, into response objects.
     *
     * @return A {@link List} of {@link LocationResponse} objects representing all available locations.
     * Returns an empty list if the table has no entries.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK
     * encounters a service or network error during the scan operation.
     */
    public List<LocationResponse> getAllLocations() {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        return scanResponse.items().stream()
                .map(LocationResponseMapper::fromAttributeValue)
                .toList();
    }

    /**
     * Retrieves a lightweight list of all locations containing only the ID and address.
     * <p>
     * This method utilizes a full table Scan to retrieve the entire dataset for UI components
     * like dropdown menus. It optimizes network bandwidth and backend memory usage by applying
     * a ProjectionExpression, ensuring DynamoDB only transmits the explicitly requested fields.
     *
     * @return A {@link List} of {@link LocationBriefResponse} objects. Returns an empty list
     * if the table has no entries.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK
     * encounters a service or network error during the scan operation.
     */
    public List<LocationBriefResponse> getLocationOptions() {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .projectionExpression("locationId, address")
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        return scanResponse.items().stream()
                .map(item -> new LocationBriefResponse(
                        DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId"),
                        DynamoDbAttributeHelper.getStringOrEmpty(item, "address")
                ))
                .toList();
    }

    /**
     * Quickly verifies if a specific restaurant location exists in the database.
     * <p>
     * This method performs a highly efficient GetItem lookup by Primary Key. It uses a
     * ProjectionExpression to fetch only the locationId, minimizing network payload and
     * Lambda memory usage since the full item details are not needed.
     *
     * @param locationId The unique identifier of the Location to search for.
     * @param logger     The LambdaLogger instance to record any AWS SDK exceptions.
     * @return {@code true} if the Location exists, {@code false} if it does not or if an error occurred.
     */
    public boolean locationExists(String locationId, LambdaLogger logger) {
        try {
            var request = GetItemRequest.builder()
                    .tableName(LOCATIONS_TABLE_NAME)
                    .key(Map.of("locationId", DynamoDbMapper.str(locationId)))
                    .projectionExpression("locationId")
                    .build();

            return dynamoDB.getItem(request).hasItem();
        } catch (Exception e) {
            logger.log("ERROR getting location: " + e.getClass().getName() + " - " + e.getMessage());
            return false;
        }
    }

    /**
     * Retrieves the complete details of a single restaurant location by its unique ID.
     * <p>
     * This method performs a highly efficient GetItem lookup directly against the DynamoDB
     * table's Primary Key. Because it targets an exact match on the partition key, it is
     * the fastest and most cost-effective way to retrieve a single location's data.
     *
     * @param locationId The unique identifier of the location to retrieve.
     * @return A {@link LocationResponse} object containing the location's full details,
     * or {@code null} if no location is found matching the provided ID.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the AWS SDK
     * encounters a service or network error during the lookup.
     */
    public LocationResponse getLocationById(String locationId) {
        var result = dynamoDB.getItem(
                GetItemRequest.builder()
                        .tableName(LOCATIONS_TABLE_NAME)
                        .key(Map.of("locationId",
                                AttributeValue.builder().s(locationId).build()))
                        .build()
        );
        if (result.hasItem()) {
            return LocationResponseMapper.fromAttributeValue(result.item());
        }
        return null;
    }

    /**
     * Retrieves the physical address of a specific location by its ID.
     * <p>
     * Refactored from a Scan to a GetItemRequest for maximum efficiency. This method
     * targets the Primary Key directly and uses a ProjectionExpression to retrieve
     * only the {@code address} field, minimizing network overhead.
     *
     * @param locationId The unique identifier of the location.
     * @return The address string of the location, or an empty string if the location
     * does not exist.
     * @throws software.amazon.awssdk.services.dynamodb.model.DynamoDbException if the
     * AWS SDK encounters a service error.
     */
    public String getLocationAddressById(String locationId) {
        var request = GetItemRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .key(Map.of("locationId", DynamoDbMapper.str(locationId)))
                .projectionExpression("address")
                .build();

        var result = dynamoDB.getItem(request);

        if (result.hasItem()) {
            return DynamoDbAttributeHelper.getStringOrEmpty(result.item(), "address");
        }

        return "";
    }

    /**
     * Atomically updates the running rating total and review count for a specific location.
     * <p>
     * This method uses DynamoDB's native {@code ADD} operation to safely increment or
     * decrement the {@code ratingSum} and {@code ratingCount} attributes without the risk
     * of race conditions during concurrent updates. If these attributes do not already
     * exist on the item, DynamoDB will automatically initialize them at 0 before adding.
     *
     * @param locationId   The unique identifier of the location (mapped to the {@code locationId} partition key).
     * @param scoreDelta The value to add to the total rating sum.
     * Use a positive value for new reviews (e.g., +5),
     * a negative value for deleted reviews (e.g., -4),
     * or the difference (newScore - oldScore) for updated reviews.
     * @param countDelta The value to add to the total rating count.
     * Use 1 for a new review, -1 for a deleted review, and 0 for an updated review.
     */
    public void updateLocationRating(String locationId, int scoreDelta, int countDelta) {

        String updateExpression = "ADD ratingSum :scoreDelta, ratingCount :countDelta";

        Map<String, AttributeValue> expressionAttributeValues = Map.of(
                ":scoreDelta", DynamoDbMapper.num(String.valueOf(scoreDelta)),
                ":countDelta", DynamoDbMapper.num(String.valueOf(countDelta))
        );

        UpdateItemRequest updateRequest = UpdateItemRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .key(Map.of("locationId", DynamoDbMapper.str(locationId)))
                .updateExpression(updateExpression)
                .expressionAttributeValues(expressionAttributeValues)
                .build();

        dynamoDB.updateItem(updateRequest);
    }
}
