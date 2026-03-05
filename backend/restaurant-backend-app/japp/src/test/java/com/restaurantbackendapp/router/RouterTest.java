package com.restaurantbackendapp.router;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RouterTest {
    Router router;

    @BeforeEach
    void setUp() {
        router = new Router();
    }

    @Test
    void resolvesStaticPath() {
        RouteHandler handler = new TestHandler("GET", "/reservations");
        router.register(handler);
        var resolved = router.resolve("GET", "/reservations");
        assertNotNull(resolved);
        assertEquals(handler, resolved.handler());
        assertTrue(resolved.pathParams().isEmpty());
    }

    @Test
    void returnsNullWhenRouteNotFound() {
        RouteHandler handler = new TestHandler("GET", "/reservations");
        router.register(handler);
        var resolved = router.resolve("GET", "/test");
        assertNull(resolved);
    }

    @Test
    void returnsNullWhenMethodDoesntMatch() {
        RouteHandler handler = new TestHandler("GET", "/reservations");
        router.register(handler);
        var resolved = router.resolve("POST", "/reservations");
        assertNull(resolved);
    }

    @Test
    void resolvesPathWithSinglePathParameter() {
        RouteHandler handler = new TestHandler("GET", "/reservations/{id}");
        router.register(handler);
        var resolved = router.resolve("GET", "/reservations/1");
        assertNotNull(resolved);
        assertEquals(handler, resolved.handler());
        assertEquals("1", resolved.pathParams().get("id"));
    }

    @Test
    void resolvesPathWithMultiplePathParameters() {
        RouteHandler handler = new TestHandler("POST", "/reservations/{reservationId}/order/{dishId}");
        router.register(handler);
        var resolved = router.resolve("POST", "/reservations/1/order/2");
        assertNotNull(resolved);
        assertEquals(handler, resolved.handler());
        assertEquals("1", resolved.pathParams().get("reservationId"));
        assertEquals("2", resolved.pathParams().get("dishId"));
    }

    @Test
    void doesntMatchWhenPathStructureIsDifferent() {
        RouteHandler handler = new TestHandler("POST", "/reservations/{reservationId}/order/{dishId}");
        router.register(handler);
        var resolved = router.resolve("POST", "/reservations/order/2");
        assertNull(resolved);
    }

    @Test
    void doesntMatchWhenTrailingCharactersInPath() {
        RouteHandler handler = new TestHandler("GET", "/reservations");
        router.register(handler);
        var resolved = router.resolve("GET", "/reservations/new-resource?param=value&p2=v2");
        assertNull(resolved);

        resolved = router.resolve("GET", "/reservationss?");
        assertNull(resolved);
    }

    private static class TestHandler implements RouteHandler {
        String method;
        String path;

        TestHandler(String method, String path) {
            this.method = method;
            this.path = path;
        }

        @Override
        public String method() {
            return method;
        }

        @Override
        public String path() {
            return path;
        }

        @Override
        public APIGatewayProxyResponseEvent handle(APIGatewayProxyRequestEvent request, Context context, Map<String, String> pathParams) {
            return null;
        }
    }
}