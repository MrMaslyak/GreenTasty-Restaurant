package com.restaurantbackendapp;

import com.restaurantbackendapp.handler.RefreshTokenHandler;
import com.restaurantbackendapp.handler.SignInHandler;
import com.restaurantbackendapp.handler.SignOutHandler;
import com.restaurantbackendapp.handler.SignUpHandler;
import com.restaurantbackendapp.router.Router;

/**
 * Registry of all application routes. Add RouteHandlers here to use them.
 */
public class Routes {
    /**
     * Constructs and returns Router.
     *
     * @return A Router object with predefined handlers.
     */
    public static Router initRouter() {
        final Router router = new Router();
        router.register(new SignInHandler());
        router.register(new SignUpHandler());
        router.register(new RefreshTokenHandler());
        router.register(new SignOutHandler());
        return router;
    }
}
