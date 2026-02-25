package com.restaurantbackendapp.Helper;


import com.restaurantbackendapp.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SeedHelper {

    private final DynamoDbClient dynamoDB;

    public SeedHelper(DynamoDbClient dynamoDB) {
        this.dynamoDB = dynamoDB;
    }

    // ─── DynamoDB operations ───────────────────────────────

    public void putItems(String tableName,
                         List<Map<String, AttributeValue>> items,
                         String pkName) {
        for (Map<String, AttributeValue> item : items) {
            putItem(tableName, item, pkName);
        }
    }

    public void putItem(String tableName,
                        Map<String, AttributeValue> item,
                        String pkName) {
        try {
            dynamoDB.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(item)
                    .conditionExpression("attribute_not_exists(#pk)")
                    .expressionAttributeNames(Map.of("#pk", pkName))
                    .build());
            System.out.println("✅ Inserted into " + tableName
                    + ": " + item.get(pkName).s());
        } catch (ConditionalCheckFailedException e) {
            System.out.println("⏭ Already exists, skipping: "
                    + item.get(pkName).s());
        }
    }

    // ─── AttributeValue builders ───────────────────────────

    public AttributeValue str(String val) {
        return AttributeValue.builder().s(val).build();
    }

    public AttributeValue num(String val) {
        return AttributeValue.builder().n(val).build();
    }

    public AttributeValue bool(boolean val) {
        return AttributeValue.builder().bool(val).build();
    }

    public AttributeValue strList(String... values) {
        return AttributeValue.builder()
                .l(Arrays.stream(values)
                        .map(v -> AttributeValue.builder().s(v).build())
                        .toList())
                .build();
    }



    // ─── Model → Map converters ────────────────────────────────

    public Map<String, AttributeValue> userToMap(User user) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("userId",    str(user.userId));
        map.put("email",     str(user.email));
        map.put("firstName", str(user.firstName));
        map.put("lastName",  str(user.lastName));
        map.put("role",      str(user.role));
        map.put("createdAt", str(user.createdAt));
        map.put("updatedAt", str(user.updatedAt));
        if (user.photoUrl != null) {
            map.put("photoUrl", str(user.photoUrl));
        }
        return map;
    }

    public Map<String, AttributeValue> reservationToMap(Reservation res) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("reservationId", str(res.reservationId));
        map.put("waiterId",      str(res.waiterId));
        map.put("tableId",       str(res.tableId));
        map.put("locationId",    str(res.locationId));
        map.put("guestsCount",   num(String.valueOf(res.guestsCount)));
        map.put("startTime",     str(res.startTime));
        map.put("endTime",       str(res.endTime));
        map.put("status",        str(res.status));
        map.put("isAnonymous",   bool(res.isAnonymous));
        map.put("createdBy",     str(res.createdBy));
        map.put("createdAt",     str(res.createdAt));
        // nullable — только если не анонимный
        if (res.customerId != null) {
            map.put("customerId", str(res.customerId));
        }
        return map;
    }

    public Map<String, AttributeValue> orderToMap(Order order) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("orderId",       str(order.orderId));
        map.put("reservationId", str(order.reservationId));
        map.put("waiterId",      str(order.waiterId));
        map.put("totalPrice",    num(String.valueOf(order.totalPrice)));
        map.put("status",        str(order.status));
        map.put("createdAt",     str(order.createdAt));
        map.put("dishes",        dishListToAttr(order.dishes));
        // completedAt nullable — только если заказ закрыт
        if (order.completedAt != null) {
            map.put("completedAt", str(order.completedAt));
        }
        return map;
    }

    public Map<String, AttributeValue> feedbackToMap(Feedback fb) {
        Map<String, AttributeValue> map = new HashMap<>();
        map.put("feedbackId",    str(fb.feedbackId));
        map.put("reservationId", str(fb.reservationId));
        map.put("type",          str(fb.type));
        map.put("rating",        num(String.valueOf(fb.rating)));
        map.put("isAnonymous",   bool(fb.isAnonymous));
        map.put("isModerated",   bool(fb.isModerated));
        map.put("createdAt",     str(fb.createdAt));
        map.put("updatedAt",     str(fb.updatedAt));
        // nullable поля
        if (fb.customerId != null) {
            map.put("customerId", str(fb.customerId));
        }
        if (fb.comment != null) {
            map.put("comment", str(fb.comment));
        }
        return map;
    }

    private AttributeValue dishListToAttr(List<DishItem> dishes) {
        return AttributeValue.builder()
                .l(dishes.stream()
                        .map(dish -> {
                            Map<String, AttributeValue> dishMap = new HashMap<>();
                            dishMap.put("dishId",       str(dish.dishId));
                            dishMap.put("name",         str(dish.name));
                            dishMap.put("description",  str(dish.description));
                            dishMap.put("quantity",     num(String.valueOf(dish.quantity)));
                            dishMap.put("pricePerUnit", num(String.valueOf(dish.pricePerUnit)));
                            return AttributeValue.builder().m(dishMap).build();
                        })
                        .toList())
                .build();
    }
}
