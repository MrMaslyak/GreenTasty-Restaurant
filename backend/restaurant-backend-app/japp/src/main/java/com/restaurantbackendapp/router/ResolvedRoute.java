package com.restaurantbackendapp.router;

import java.util.Map;

/**
 * A route resolved by a Router
 * @see com.restaurantbackendapp.router.Router
 * @param handler The handler registered for this route.
 * @param pathParams The request params.
 */
public record ResolvedRoute(RouteHandler handler, Map<String, String> pathParams) {
}
