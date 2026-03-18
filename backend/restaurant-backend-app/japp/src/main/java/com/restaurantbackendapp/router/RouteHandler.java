package com.restaurantbackendapp.router;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.restaurantbackendapp.exception.ItemNotFoundException;

import java.nio.file.AccessDeniedException;
import java.util.Map;

/**
 * A route handler for an HTTP method of a resource.
 * Expected request parameter notation in path: <code>/path/{param}/morepath</code>
 * WARNING: param names in path must be unique.
 */
public interface RouteHandler {
    String method();

    String path();

    APIGatewayProxyResponseEvent handle(
            APIGatewayProxyRequestEvent request,
            Context context,
            Map<String, String> pathParams
    ) throws AccessDeniedException, ItemNotFoundException;
}
