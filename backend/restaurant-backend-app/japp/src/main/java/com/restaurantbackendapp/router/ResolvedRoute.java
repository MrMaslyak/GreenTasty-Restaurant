package com.restaurantbackendapp.router;

import java.util.Map;

public record ResolvedRoute(RouteHandler handler, Map<String, String> pathParams) {
}
