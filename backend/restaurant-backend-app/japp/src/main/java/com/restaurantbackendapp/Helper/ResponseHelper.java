package com.restaurantbackendapp.Helper;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

public class ResponseHelper {
    /**
     * Create a response with statusCode, headers and JSON body.
     * @param statusCode HTTP status code to use
     * @param body Object to return as body JSON
     * @param objectMapper ObjectMapper to use
     * @param headers Headers to include. Content-Type is set to application/json unless specified otherwise
     * @return Generated APIGatewayProxyResponseEvent
     */
    public static APIGatewayProxyResponseEvent createSimpleResponse(
            int statusCode,
            Object body,
            ObjectMapper objectMapper,
            Map<String, String> headers
    ) {
        headers.putIfAbsent("Content-Type", "application/json");
        String bodyString;
        try {
            bodyString = objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            bodyString = "{\"message\": \"Internal serialization error\"}";
        }
        return new APIGatewayProxyResponseEvent()
                .withStatusCode(statusCode)
                .withBody(bodyString)
                .withHeaders(headers);
    }
}
