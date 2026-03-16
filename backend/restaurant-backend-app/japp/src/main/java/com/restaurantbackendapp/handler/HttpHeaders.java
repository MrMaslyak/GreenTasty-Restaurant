package com.restaurantbackendapp.handler;

import java.util.Map;

public final class HttpHeaders {

    private HttpHeaders() {}

    public static final Map<String, String> DEFAULT_CORS = Map.of(
            "Content-Type", "application/json",
            "Access-Control-Allow-Headers", "Content-Type,X-Amz-Date,Authorization,X-Api-Key,X-Amz-Security-Token",
            "Access-Control-Allow-Origin", "*",
            "Access-Control-Allow-Methods", "*",
            "Accept-Version", "*"
    );
}