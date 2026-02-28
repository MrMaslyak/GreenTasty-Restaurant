package com.restaurantbackendapp.router;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Router's internal route definition used for path and method matching.
 * Matches parametrized paths based on a generated regex.
 */
public class RouteDefinition {
    final String method;
    final String rawPath;
    final Pattern pathPattern;
    final List<String> paramNames = new ArrayList<>();
    final RouteHandler handler;

    public RouteDefinition(RouteHandler handler) {
        this.method = handler.method();
        this.rawPath = handler.path();
        this.pathPattern = buildPattern(rawPath);
        this.handler = handler;
    }

    private Pattern buildPattern(String path) {
        StringBuilder regex = new StringBuilder();
        String[] parts = path.split("/");

        for (var part : parts) {
            if (part.isEmpty()) continue;

            regex.append("/");

            // We use {} to denote a path parameter, e.g. /reservations/{id}
            if (part.startsWith("{") && part.endsWith("}")) {
                paramNames.add(part.substring(1, part.length() - 1));
                regex.append("([^/]+)");
            } else {
                regex.append(part);
            }
        }

        return Pattern.compile("^" + regex.toString() + "$");
    }

    /**
     * Checks whether method and path match RouteDefinition's method and path scheme.
     * @param method HTTP method to test
     * @param path Request path to test
     * @return True if method and path match, false otherwise.
     */
    public boolean matches(String method, String path) {
        return this.method.equals(method) && pathPattern.matcher(path).matches();
    }

    /**
     * Gets request parameters from path.
     * @param path Request path
     * @return A map of parameter names and corresponding values.
     */
    public Map<String, String> getParamValues(String path) {
        var matcher = pathPattern.matcher(path);
        if (!matcher.matches()) return Map.of();

        Map<String, String> paramValues = new HashMap<>();
        for (int i = 0; i < paramNames.size(); i++) {
            paramValues.put(paramNames.get(i), matcher.group(i + 1));
        }
        return paramValues;
    }

    public RouteHandler handler() {
        return handler;
    }
}
