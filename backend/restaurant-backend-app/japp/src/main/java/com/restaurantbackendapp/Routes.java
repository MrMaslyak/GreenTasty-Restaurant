package com.restaurantbackendapp;

import com.restaurantbackendapp.router.RouteHandler;
import com.restaurantbackendapp.router.Router;

import javax.inject.Inject;
import java.util.Set;

/**
 * Registry of all application routes. To add new RouteHandlers, use RouteHandlerModule.
 * @see com.restaurantbackendapp.di.RouteHandlersModule
 */
public class Routes {
    final Set<RouteHandler> routes;

    @Inject
    public Routes(Set<RouteHandler> routes) {
        this.routes = routes;
    }

    /**
     * Constructs and returns Router.
     *
     * @return A Router object with predefined handlers.
     */
    public Router initRouter() {
        final Router router = new Router();
        for (var handler : routes) {
            router.register(handler);
        }
        return router;
    }
}
