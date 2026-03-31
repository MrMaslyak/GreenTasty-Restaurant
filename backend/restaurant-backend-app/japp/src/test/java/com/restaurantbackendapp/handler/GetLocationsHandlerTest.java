package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.locations.GetLocationsHandler;
import com.restaurantbackendapp.model.response.LocationResponse;
import com.restaurantbackendapp.service.LocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetLocationsHandlerTest {
    @Mock
    private LocationService locationService;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private GetLocationsHandler handler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        lenient().when(context.getLogger()).thenReturn(logger);
        objectMapper = new ObjectMapper();
        handler = new GetLocationsHandler(objectMapper, locationService);
    }

    @Test
    void shouldReturn200WithLocationsWhenDatabaseHasLocations() throws JacksonException {
        List<LocationResponse> mockLocations = Arrays.asList(
                new LocationResponse("loc-001", "123 Main St, NYC", "Description 1", 100, 50.0, "url1", 4.5),
                new LocationResponse("loc-002", "456 Oak Ave, LA", "Description 2", 50, 40.0, "url2", 4.8)
        );
        when(locationService.getAllLocations()).thenReturn(mockLocations);

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getBody());

        List<LocationResponse> returnedLocations = parseLocationList(response.getBody());
        assertEquals(2, returnedLocations.size());
        assertEquals("loc-001", returnedLocations.get(0).id());
        assertEquals("loc-002", returnedLocations.get(1).id());
    }

    @Test
    void shouldReturnEmptyArrayWhenDatabaseHasNoLocations() throws JacksonException {
        when(locationService.getAllLocations()).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertEquals(200, response.getStatusCode());
        List<LocationResponse> returnedLocations = parseLocationList(response.getBody());
        assertTrue(returnedLocations.isEmpty());
    }

    @Test
    void shouldHaveCorsHeadersInResponse() {
        when(locationService.getAllLocations()).thenReturn(Collections.emptyList());

        APIGatewayProxyResponseEvent response = handler.handle(new APIGatewayProxyRequestEvent(), context, null);

        assertNotNull(response.getHeaders());
        assertEquals("application/json", response.getHeaders().get("Content-Type"));
        assertEquals("*", response.getHeaders().get("Access-Control-Allow-Origin"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Headers"));
        assertTrue(response.getHeaders().containsKey("Access-Control-Allow-Methods"));
    }

    @Test
    @DisplayName("Should return GET as the HTTP method")
    void method_shouldReturnGet() {
        assertEquals("GET", handler.method());
    }

    @Test
    @DisplayName("Should return /locations as the routing path")
    void path_shouldReturnLocationsPath() {
        assertEquals("/locations", handler.path());
    }

    // ==== HELPER ====
    private List<LocationResponse> parseLocationList(String body) throws JacksonException {
        Map<String, List<LocationResponse>> responseMap = objectMapper.readValue(
                body,
                new TypeReference<Map<String, List<LocationResponse>>>() {}
        );
        return responseMap.get("locations");
    }
}
