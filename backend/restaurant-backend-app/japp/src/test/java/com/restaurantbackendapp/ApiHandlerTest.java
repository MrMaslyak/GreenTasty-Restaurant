package com.restaurantbackendapp;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurantbackendapp.handler.HttpHeaders;
import com.restaurantbackendapp.router.ResolvedRoute;
import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.router.Router;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiHandlerTest {

    @Mock
    private Router router;

    @Mock
    private Context context;

    @Mock
    private LambdaLogger logger;

    private ObjectMapper objectMapper;
    private ApiHandler apiHandler;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        apiHandler = instantiateWithoutConstructor();
        setField(apiHandler, "router", router);
        setField(apiHandler, "objectMapper", objectMapper);
        when(context.getLogger()).thenReturn(logger);
    }

    @Test
    void handleRequestShouldReturn404WhenRouteIsNotFound() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHttpMethod("GET")
                .withPath("/missing");
        when(router.resolve("GET", "/missing")).thenReturn(null);

        APIGatewayProxyResponseEvent response = apiHandler.handleRequest(request, context);

        assertEquals(404, response.getStatusCode());
        assertEquals(HttpHeaders.DEFAULT_CORS, response.getHeaders());
        assertEquals("Route not found: GET /missing", messageOf(response));
        verify(router).resolve("GET", "/missing");
        verify(logger).log("FULL REQUEST: " + request);
        verify(logger).log("Request: GET /missing");
    }

    @Test
    void handleRequestShouldDelegateToResolvedRouteHandler() {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHttpMethod("POST")
                .withPath("/reports/monthly");
        RouteHandler routeHandler = mock(RouteHandler.class);
        Map<String, String> pathParams = Map.of("scope", "monthly");
        ResolvedRoute resolvedRoute = new ResolvedRoute(routeHandler, pathParams);
        APIGatewayProxyResponseEvent expectedResponse = new APIGatewayProxyResponseEvent()
                .withStatusCode(202)
                .withBody("queued");

        when(router.resolve("POST", "/reports/monthly")).thenReturn(resolvedRoute);
        when(routeHandler.handle(request, context, pathParams)).thenReturn(expectedResponse);

        APIGatewayProxyResponseEvent actualResponse = apiHandler.handleRequest(request, context);

        assertSame(expectedResponse, actualResponse);
        verify(router).resolve("POST", "/reports/monthly");
        verify(routeHandler).handle(request, context, pathParams);
        verify(logger).log("FULL REQUEST: " + request);
        verify(logger).log("Request: POST /reports/monthly");
    }

    @Test
    void handleRequestShouldReturn500WhenRouteResolutionThrows() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHttpMethod("DELETE")
                .withPath("/reports/broken");
        RuntimeException failure = new RuntimeException("routing failed");
        when(router.resolve("DELETE", "/reports/broken")).thenThrow(failure);

        APIGatewayProxyResponseEvent response = apiHandler.handleRequest(request, context);

        assertEquals(500, response.getStatusCode());
        assertEquals(HttpHeaders.DEFAULT_CORS, response.getHeaders());
        assertEquals("Internal server error", messageOf(response));
        verify(logger).log(argThat((String message) ->
                message.contains("Error: routing failed") && message.contains(RuntimeException.class.getName())
        ));
    }

    @Test
    void handleRequestShouldReturn500WhenDelegatedHandlerThrows() throws Exception {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent()
                .withHttpMethod("PUT")
                .withPath("/reports/summary");
        RouteHandler routeHandler = mock(RouteHandler.class);
        ResolvedRoute resolvedRoute = new ResolvedRoute(routeHandler, Map.of("type", "summary"));
        IllegalStateException failure = new IllegalStateException("handler failed");

        when(router.resolve("PUT", "/reports/summary")).thenReturn(resolvedRoute);
        when(routeHandler.handle(request, context, resolvedRoute.pathParams())).thenThrow(failure);

        APIGatewayProxyResponseEvent response = apiHandler.handleRequest(request, context);

        assertEquals(500, response.getStatusCode());
        assertEquals(HttpHeaders.DEFAULT_CORS, response.getHeaders());
        assertEquals("Internal server error", messageOf(response));
        verify(routeHandler).handle(request, context, resolvedRoute.pathParams());
        verify(logger).log(argThat((String message) ->
                message.contains("Error: handler failed") && message.contains(IllegalStateException.class.getName())
        ));
    }

    private String messageOf(APIGatewayProxyResponseEvent response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("message").asText();
    }

    private ApiHandler instantiateWithoutConstructor() throws Exception {
        return (ApiHandler) getUnsafe().allocateInstance(ApiHandler.class);
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = ApiHandler.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private Unsafe getUnsafe() throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        return (Unsafe) unsafeField.get(null);
    }
}
