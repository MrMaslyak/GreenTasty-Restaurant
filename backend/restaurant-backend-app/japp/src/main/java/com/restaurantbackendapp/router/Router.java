package com.restaurantbackendapp.router;

import java.util.ArrayList;
import java.util.List;

/**
 * A router that resolves routes based on HTTP method and request path. Supports path parameters.
 */
public class Router {
    final List<RouteDefinition> routes;

    public Router() {
        routes = new ArrayList<>();
    }

    public Router(List<RouteDefinition> routes) {
        this.routes = routes;
    }

    /**
     * Adds a new route definition for the router.
     * @param handler RouteHandler to add
     */
    public void register(RouteHandler handler) {
        routes.add(new RouteDefinition(handler));
    }

    /**
     * Searches for HTTP method and request path in registered routes.
     * @param method HTTP method to test
     * @param path Request path to test
     * @return ResolvedRoute if matching definition was found, null otherwise.
     */
    public ResolvedRoute resolve(String method, String path) {
        for (var route : routes) {
            if (route.matches(method, path)) {
                return new ResolvedRoute(route.handler(), route.getParamValues(path));
            }
        }
        return null;
    }
}
