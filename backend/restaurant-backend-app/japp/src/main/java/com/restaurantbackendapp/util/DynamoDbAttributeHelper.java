package com.restaurantbackendapp.util;

import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.util.Map;

public class DynamoDbAttributeHelper {

    private DynamoDbAttributeHelper() {
    }

    /**
     * Gets a string value from the DynamoDB item map, or returns an empty string if the key is missing or the value is null.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return String value or empty string if key is missing/null
     */
    public static String getStringOrEmpty(Map<String, AttributeValue> item, String key) {
        return item.containsKey(key) && item.get(key).s() != null ? item.get(key).s() : "";
    }

    /**
     * Gets an integer value from the DynamoDB item map, or returns null if the key is missing, the value is null,
     * or cannot be parsed as an integer.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return Integer value or null if key is missing or invalid
     */
    public static Integer getIntegerOrNull(Map<String, AttributeValue> item, String key) {
        if (item.containsKey(key) && item.get(key).n() != null) {
            try {
                return Integer.parseInt(item.get(key).n());
            } catch (NumberFormatException ignored) {
                // keep null
            }
        }
        return null;
    }

    /**
     * Gets a double value from the DynamoDB item map, or returns null if the key is missing, the value is null,
     * or cannot be parsed as a double.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return Double value or null if key is missing or invalid
     */
    public static Double getDoubleOrNull(Map<String, AttributeValue> item, String key) {
        if (item.containsKey(key) && item.get(key).n() != null) {
            try {
                return Double.parseDouble(item.get(key).n());
            } catch (NumberFormatException ignored) {
                // keep null
            }
        }
        return null;
    }

    /**
     * Gets a boolean value from the DynamoDB item map, or returns null if the key is missing or the value is null.
     *
     * @param item Item map to search
     * @param key  Key to look for
     * @return Boolean value or null if key is missing or null
     */
    public static Boolean getBooleanOrNull(Map<String, AttributeValue> item, String key) {
        if (item.containsKey(key) && item.get(key).bool() != null) {
            return item.get(key).bool();
        }
        return null;
    }
}
