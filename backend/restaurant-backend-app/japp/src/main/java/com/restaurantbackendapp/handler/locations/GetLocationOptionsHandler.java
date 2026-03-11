package com.restaurantbackendapp.handler.locations;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.di.annotation.TablePrefix;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.util.DynamoDbAttributeHelper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.restaurantbackendapp.util.ResponseHelper.createSimpleResponse;

public class GetLocationOptionsHandler implements RouteHandler {

    private final ObjectMapper objectMapper;
    private final DynamoDbClient dynamoDB;
    private final String TABLE_PREFIX;

    private final Map<String, String> HEADERS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );

    @Inject
    public GetLocationOptionsHandler(
            @TablePrefix String tablePrefix,
            ObjectMapper objectMapper,
            DynamoDbClient dynamoDB
    ) {
        this.TABLE_PREFIX = tablePrefix;
        this.objectMapper = objectMapper;
        this.dynamoDB = dynamoDB;
    }

    @Override
    public String method() {
        return "GET";
    }

    @Override
    public String path() {
        return "/locations/select-options";
    }

    @Override
    public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
        try {
            ScanRequest scanRequest = ScanRequest.builder()
                    .tableName(TABLE_PREFIX + "-Locations")
                    .projectionExpression("locationId, address")
                    .build();

            ScanResponse scanResponse = dynamoDB.scan(scanRequest);

            List<LocationBriefResponse> locations = new ArrayList<>();
            for (var item : scanResponse.items()) {
                String id = DynamoDbAttributeHelper.getStringOrEmpty(item, "locationId");
                String address = DynamoDbAttributeHelper.getStringOrEmpty(item, "address");
                locations.add(new LocationBriefResponse(id, address));
            }

            return createSimpleResponse(200, Map.of("locations", locations), objectMapper, HEADERS);

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getClass().getName() + " - " + e.getMessage());
            return createSimpleResponse(500, Map.of("message", "Internal server error"), objectMapper, HEADERS);
        }
    }
}