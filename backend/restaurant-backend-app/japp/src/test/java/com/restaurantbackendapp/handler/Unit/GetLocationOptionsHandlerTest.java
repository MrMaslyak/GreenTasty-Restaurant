package com.restaurantbackendapp.handler.Unit;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.locations.GetLocationOptionsHandler;
import com.restaurantbackendapp.model.response.LocationBriefResponse;
import com.restaurantbackendapp.service.LocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetLocationOptionsHandlerTest {

    @Mock
    private LocationService locationService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger lambdaLogger;

    private ObjectMapper objectMapper;
    private GetLocationOptionsHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        lenient().when(context.getLogger()).thenReturn(lambdaLogger);
        handler = new GetLocationOptionsHandler(objectMapper, locationService);
    }

    @Test
    @DisplayName("Should return 200 OK with locations when successful")
    void shouldReturn200WithMultipleLocations() {
        List<LocationBriefResponse> mockLocations = Arrays.asList(
                new LocationBriefResponse("loc-001", "123 Main St, NYC"),
                new LocationBriefResponse("loc-002", "456 Oak Ave, LA")
        );
        when(locationService.getLocationOptions()).thenReturn(mockLocations);

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertEquals(2, locations.size());
        assertEquals("loc-001", locations.get(0).id());
        assertEquals("123 Main St, NYC", locations.get(0).address());
    }

    @Test
    @DisplayName("Should include correct CORS headers in response")
    void shouldIncludeCorsHeaders() {
        when(locationService.getLocationOptions()).thenReturn(Collections.emptyList());

        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    @DisplayName("Should return 200 with empty list when service returns no options")
    void shouldReturn200WithEmptyList() {
        // Arrange
        when(locationService.getLocationOptions()).thenReturn(Collections.emptyList());
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();

        // Act
        APIGatewayProxyResponseEvent response = handler.handle(request, context, new HashMap<>());

        // Assert
        assertEquals(200, response.getStatusCode());
        List<LocationBriefResponse> locations = parseLocationList(response.getBody());
        assertTrue(locations.isEmpty());
    }

    // ===== HANDLER INTERFACE TESTS =====

    @Test
    @DisplayName("Should have GET as HTTP method")
    void shouldHaveGetMethod() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Should have correct path")
    void shouldHaveCorrectPath() {
        assertEquals("/locations/select-options", handler.path());
    }

    // ===== HELPER METHODS =====

    private List<LocationBriefResponse> parseLocationList(String body) {
        try {
            Map<String, List<LocationBriefResponse>> responseMap = objectMapper.readValue(
                    body,
                    new TypeReference<Map<String, List<LocationBriefResponse>>>() {}
            );
            return responseMap.get("locations");
        } catch (IOException e) {
            fail("Failed to parse response: " + e.getMessage());
            return Collections.emptyList();
        }
    }
}