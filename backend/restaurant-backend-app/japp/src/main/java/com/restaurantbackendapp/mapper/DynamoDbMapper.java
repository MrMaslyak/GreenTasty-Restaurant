package com.restaurantbackendapp.mapper;

import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class DynamoDbMapper {

    public static AttributeValue str(String val) {
        return AttributeValue.builder().s(val).build();
    }

    public static AttributeValue num(String val) {
        return AttributeValue.builder().n(val).build();
    }

    public static AttributeValue bool(boolean val) {
        return AttributeValue.builder().bool(val).build();
    }

    public static String now() {
        return Instant.now().toString();
    }

    public static Map<String, AttributeValue> userItem(
            String userId, String email, String firstName,
            String lastName, String role) {

        String now = now();
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("userId",    str(userId));
        item.put("email",     str(email));
        item.put("firstName", str(firstName));
        item.put("lastName",  str(lastName));
        item.put("searchString",  str(firstName + " " + lastName + " " + email));
        item.put("role",      str(role));
        item.put("createdAt", str(now));
        item.put("updatedAt", str(now));
        return item;
    }
}