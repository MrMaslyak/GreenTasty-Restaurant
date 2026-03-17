package com.restaurantbackendapp.repository;

import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.mapper.DynamoDbMapper;
import com.restaurantbackendapp.mapper.LocationResponseMapper;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import com.restaurantbackendapp.util.S3Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class LocationRepository {
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;
    private final S3Service s3Service;
    private final String LOCATIONS_TABLE_NAME;

    @Inject
    public LocationRepository(DynamoDbClient dynamoDB, @TablePrefix String tablePrefix, S3Service s3Service) {
        this.dynamoDB = dynamoDB;
        this.TABLE_PREFIX = tablePrefix;
        this.s3Service = s3Service;
        this.LOCATIONS_TABLE_NAME = TABLE_PREFIX + "-Locations";
    }

    /**
     * Extracted from GetLocationsHandler.
     * Retrieves a full list of all locations with their complete details (including mapped S3 image URLs).
     */
    public List<LocationResponse> getAllLocations() {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        List<LocationResponse> locations = new ArrayList<>();
        for (var item : scanResponse.items()) {
            locations.add(LocationResponseMapper.fromAttributeValue(item, s3Service));
        }
        return locations;
    }

    /**
     * Extracted from GetLocationOptionsHandler.
     * Retrieves a lightweight list of locations containing only ID and address (useful for dropdowns).
     */
    public List<LocationBriefResponse> getLocationOptions() {
        ScanRequest scanRequest = ScanRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .projectionExpression("locationId, address")
                .build();

        ScanResponse scanResponse = dynamoDB.scan(scanRequest);

        List<LocationBriefResponse> locations = new ArrayList<>();
        for (var item : scanResponse.items()) {
            String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
            String address = DynamoDbAttributeHelper.getStringOrEmpty(item, "address");
            locations.add(new LocationBriefResponse(id, address));
        }
        return locations;
    }

    /**
     * Extracted from GetSpecialityDishesHandler.
     * Use this to quickly verify if a specific location ID exists in the database. Logs an error if the query fails.
     *
     * @param locationId ID of the Location to search for
     * @param logger     Logger instance to use
     * @return True if the Location exists, false if it does not or if an error occurred
     */
    public boolean locationExists(String locationId, LambdaLogger logger) {
        try {
            var result = dynamoDB.getItem(
                    software.amazon.awssdk.services.dynamodb.model.GetItemRequest.builder()
                            .tableName(LOCATIONS_TABLE_NAME)
                            .key(Map.of("locationId", DynamoDbMapper.str(locationId)))
                            .build()
            );
            return result.hasItem();
        } catch (Exception e) {
            logger.log("ERROR getting location: " + e.getClass().getName() + " - " + e.getMessage());
            return false;
        }
    }

    /**
     * Extracted from GetAvailableTablesHandler.
     * Use this to fetch a single location's full details by its ID.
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
            return LocationResponseMapper.fromAttributeValue(result.item(), s3Service);
        }
        return null;
    }

    /**
     * Extracted from GetReservationHandler.
     * Uses a ScanRequest to find a location and returns only its address string.
     * Note: During future refactoring, this can be optimized to use GetItemRequest.
     */
    public String getLocationAddressById(String locationId) {
        ScanRequest scanAddressRequest = ScanRequest.builder()
                .tableName(LOCATIONS_TABLE_NAME)
                .filterExpression("locationId = :locationId")
                .expressionAttributeValues(Map.of(
                        ":locationId", DynamoDbMapper.str(locationId)
                ))
                .build();

        ScanResponse scanAddressResponse = dynamoDB.scan(scanAddressRequest);

        if (!scanAddressResponse.items().isEmpty()) {
            return DynamoDbAttributeHelper.getStringOrEmpty(scanAddressResponse.items().get(0), "address");
        }
        return "";
    }
}
