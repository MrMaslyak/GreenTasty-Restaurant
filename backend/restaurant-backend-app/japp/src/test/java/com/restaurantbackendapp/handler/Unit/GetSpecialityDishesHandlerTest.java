package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.dishes.GetSpecialityDishesHandler;
import com.restaurantbackendapp.model.response.DishResponse;
import com.restaurantbackendapp.util.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class GetSpecialityDishesHandlerTest {

    private static final String TABLE_PREFIX = "test-prefix";

    @Mock
    private DynamoDbClient dynamoDB;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    @Mock
    private S3Service s3Service;

    private GetSpecialityDishesHandler handler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        lenient().when(s3Service.generateSignedUrl(any())).thenReturn("http://mocked-url/image.jpg");
        objectMapper = new ObjectMapper();
        handler = new GetSpecialityDishesHandler(TABLE_PREFIX, objectMapper, dynamoDB, s3Service);
    }

    private static Map<String, String> pathParams(String id) {
        return Map.of("id", id);
    }

    private static Map<String, AttributeValue> locationItem(String locationId) {
        return Map.of("locationId", AttributeValue.builder().s(locationId).build());
    }

    private static Map<String, AttributeValue> dishItem(
            String dishId,
            String name,
            String price,
            String weight,
            String imageUrl
    ) {
        return Map.ofEntries(
                Map.entry("dishId", AttributeValue.builder().s(dishId).build()),
                Map.entry("name", AttributeValue.builder().s(name).build()),
                Map.entry("price", AttributeValue.builder().n(price).build()),
                Map.entry("weight", AttributeValue.builder().n(weight).build()),
                Map.entry("imageUrl", AttributeValue.builder().s(imageUrl).build())
        );
    }

    private APIGatewayProxyResponseEvent handleWithLocationId(String locationId) {
        return handler.handle(new APIGatewayProxyRequestEvent(), context, pathParams(locationId));
    }

    @Test
    void shouldReturn200WithSpecialityDishesWhenLocationExists() throws Exception {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(locationItem("loc-1"))).build())
                .thenReturn(ScanResponse.builder().items(List.of(
                        dishItem("dish-1", "Pasta", "12.5", "350", "http://img/pasta.jpg"),
                        dishItem("dish-2", "Soup", "7.0", "250", "http://img/soup.jpg")
                )).build());

        APIGatewayProxyResponseEvent response = handleWithLocationId("loc-1");

        assertEquals(200, response.getStatusCode());
        DishResponse[] dishes = objectMapper.readValue(response.getBody(), DishResponse[].class);
        assertEquals(2, dishes.length);
        assertEquals("dish-1", dishes[0].id());
        assertEquals("Pasta", dishes[0].name());
        assertEquals(12.5, dishes[0].price());
        assertEquals(350, dishes[0].weight());
        assertEquals("http://mocked-url/image.jpg", dishes[0].imageUrl());
    }

    @Test
    void shouldReturn200WithEmptyArrayWhenLocationExistsButHasNoDishes() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(locationItem("loc-1"))).build())
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handleWithLocationId("loc-1");

        assertEquals(200, response.getStatusCode());
        assertEquals("[]", response.getBody());
    }

    @Test
    void shouldReturn404WhenLocationDoesNotExist() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent response = handleWithLocationId("missing-loc");

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));
        verify(dynamoDB, times(1)).scan(any(ScanRequest.class));
    }

    @Test
    void shouldReturn404WhenLocationLookupFailsAndLogError() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenThrow(new RuntimeException("db down"));

        APIGatewayProxyResponseEvent response = handleWithLocationId("loc-1");

        assertEquals(404, response.getStatusCode());
        assertTrue(response.getBody().contains("Location not found"));
        verify(logger).log(org.mockito.ArgumentMatchers.contains("ERROR getting location"));
    }

    @Test
    void shouldReturn500WhenMenuItemsReadFailsAndLogError() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(locationItem("loc-1"))).build())
                .thenThrow(new RuntimeException("menu scan failed"));

        APIGatewayProxyResponseEvent response = handleWithLocationId("loc-1");

        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Internal server error"));
        verify(logger).log(org.mockito.ArgumentMatchers.contains("ERROR:"));
    }

    @Test
    void shouldIncludeCorsHeadersForSuccessAndErrors() {
        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(locationItem("loc-1"))).build())
                .thenReturn(ScanResponse.builder().items(List.of()).build());

        APIGatewayProxyResponseEvent successResponse = handleWithLocationId("loc-1");
        assertCommonHeaders(successResponse);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of()).build());
        APIGatewayProxyResponseEvent notFoundResponse = handleWithLocationId("loc-404");
        assertCommonHeaders(notFoundResponse);

        when(dynamoDB.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(List.of(locationItem("loc-1"))).build())
                .thenThrow(new RuntimeException("boom"));
        APIGatewayProxyResponseEvent errorResponse = handleWithLocationId("loc-1");
        assertCommonHeaders(errorResponse);
    }

    private static void assertCommonHeaders(APIGatewayProxyResponseEvent response) {
        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Headers"));
        assertNotNull(response.getHeaders().get("Access-Control-Allow-Methods"));
    }
}

