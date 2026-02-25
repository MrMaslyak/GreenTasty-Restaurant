package com.restaurantbackendapp.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.restaurantbackendapp.Helper.SeedHelper;
import com.restaurantbackendapp.model.*;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.Instant;
import java.util.*;


public class SeedTablesHandler implements  RequestHandler<Map<String, Object>, String>{

    private final DynamoDbClient dynamoDB = DynamoDbClient.create();
    private final SeedHelper helper = new SeedHelper(dynamoDB);
    private final String TABLE_PREFIX = System.getenv("TABLE_PREFIX") != null
            ? System.getenv("TABLE_PREFIX") : "dev";

    @Override
    public String handleRequest(Map<String, Object> stringObjectMap, Context context) {
        context.getLogger().log("Starting seed...");
        seedLocations();
        seedStaffEmailList();
        seedTables();
        seedMenuItems();
        seedUsers();
        seedReservations();
        seedOrders();
        seedFeedback();

        context.getLogger().log("Seed completed!");
        return "Seed completed successfully";
    }

    private void seedLocations() {
        String tableName = TABLE_PREFIX + "-Locations";

        List<Map<String, AttributeValue>> locations = List.of(
                Map.of(
                        "locationId",  helper.str("loc-001"),
                        "name",        helper.str("Green & Tasty Downtown"),
                        "address",     helper.str("123 Main St, New York, NY"),
                        "rating",      helper.num("4.8"),
                        "imageUrl",    helper.str("https://example.com/locations/downtown.jpg"),
                        "createdAt",   helper.str(Instant.now().toString())
                ),
                Map.of(
                        "locationId",  helper.str("loc-002"),
                        "name",        helper.str("Green & Tasty Uptown"),
                        "address",     helper.str("456 Park Ave, New York, NY"),
                        "rating",      helper.num("4.6"),
                        "imageUrl",    helper.str("https://example.com/locations/uptown.jpg"),
                        "createdAt",   helper.str(Instant.now().toString())
                )
        );

        helper.putItems(tableName, locations, "locationId");
    }

    private void seedStaffEmailList() {
        String tableName = TABLE_PREFIX + "-StaffEmailList";

        List<Map<String, AttributeValue>> staffEmails = List.of(
                Map.of(
                        "email",      helper.str("waiter1@restaurant.com"),
                        "role",       helper.str("WAITER"),
                        "locationId", helper.str("loc-001"),
                        "createdAt",  helper.str(Instant.now().toString()),
                        "addedBy",    helper.str("a1b2c3d4-e5f6-7890-abcd-ef1234567890")
                ),
                Map.of(
                        "email",      helper.str("waiter2@restaurant.com"),
                        "role",       helper.str("WAITER"),
                        "locationId", helper.str("loc-002"),
                        "createdAt",  helper.str(Instant.now().toString()),
                        "addedBy",    helper.str("a1b2c3d4-e5f6-7890-abcd-ef1234567890")
                ),
                Map.of(
                        "email",      helper.str("waiter3@restaurant.com"),
                        "role",       helper.str("WAITER"),
                        "locationId", helper.str("loc-001"),
                        "createdAt",  helper.str(Instant.now().toString()),
                        "addedBy",    helper.str("a1b2c3d4-e5f6-7890-abcd-ef1234567890")
                )
        );

        helper.putItems(tableName, staffEmails, "email");
    }

    private void seedTables() {
        String tableName = TABLE_PREFIX + "-Tables";

        List<Map<String, AttributeValue>> tables = List.of(
                Map.of(
                        "tableId",    helper.str("table-001"),
                        "locationId", helper.str("loc-001"),
                        "capacity",   helper.num("2"),
                        "isActive",   helper.bool(true)
                ),
                Map.of(
                        "tableId",    helper.str("table-002"),
                        "locationId", helper.str("loc-001"),
                        "capacity",   helper.num("4"),
                        "isActive",   helper.bool(true)
                ),
                Map.of(
                        "tableId",    helper.str("table-003"),
                        "locationId", helper.str("loc-002"),
                        "capacity",   helper.num("6"),
                        "isActive",   helper.bool(true)
                )
        );

        helper.putItems(tableName, tables, "tableId");
    }

    private void seedMenuItems() {
        String tableName = TABLE_PREFIX + "-MenuItems";

        List<Map<String, AttributeValue>> dishes = List.of(
                Map.of(
                        "dishId",      helper.str("dish-001"),
                        "name",        helper.str("Fresh Strawberry Mint Salad"),
                        "category",    helper.str("APPETIZER"),
                        "price",       helper.num("12"),
                        "ingredients", helper.strList("strawberry", "mint", "olive oil", "lemon"),
                        "isAvailable", helper.bool(true),
                        "createdAt",   helper.str(Instant.now().toString())
                ),
                Map.of(
                        "dishId",     helper.str("dish-002"),
                        "name",        helper.str("Grilled Salmon"),
                        "category",    helper.str("MAIN_COURSE"),
                        "price",      helper.num("28"),
                        "ingredients", helper.strList("salmon", "lemon", "herbs", "garlic butter"),
                        "isAvailable", helper.bool(true),
                        "createdAt",   helper.str(Instant.now().toString())
                ),
                Map.of(
                        "dishId",      helper.str("dish-003"),
                        "name",        helper.str("Chocolate Lava Cake"),
                        "category",    helper.str("DESSERT"),
                        "price",       helper.num("9"),
                        "ingredients", helper.strList("chocolate", "butter", "eggs", "flour"),
                        "isAvailable", helper.bool(false), // On stop
                        "createdAt",   helper.str(Instant.now().toString())
                )
        );

        helper.putItems(tableName, dishes, "dishId");
    }

    private void seedUsers() {
        String now = Instant.now().toString();

        List<User> users = List.of(
                new User(
                        "user-001",
                        "john.smith@example.com",
                        "John", "Smith",
                        "CUSTOMER",
                        null,
                        now, now
                ),
                new User(
                        "user-002",
                        "jane.doe@example.com",
                        "Jane", "Doe",
                        "CUSTOMER",
                        "https://example.com/photos/jane.jpg",
                        now, now
                ),
                new User(
                        "user-003",
                        "waiter1@restaurant.com",
                        "Mario", "Jast",
                        "WAITER",
                        "https://example.com/photos/mario.jpg",
                        now, now
                ),
                new User(
                        "user-004",
                        "waiter2@restaurant.com",
                        "Sofia", "Brown",
                        "WAITER",
                        null,
                        now, now
                )
        );

        for (User user : users) {
            helper.putItem(TABLE_PREFIX + "-Users", helper.userToMap(user), "userId");
        }
    }

    private void seedReservations() {
        String now = Instant.now().toString();

        List<Reservation> reservations = List.of(
                // Обычная бронь от Customer
                new Reservation(
                        "res-001",
                        "user-001",           // customerId
                        "user-003",           // waiterId
                        "table-001",
                        "loc-001",
                        2,
                        "2026-03-01T12:00:00Z",
                        "2026-03-01T13:30:00Z",
                        "Reserved",
                        false,
                        "CUSTOMER",
                        now
                ),
                // Бронь от Waiter для Customer
                new Reservation(
                        "res-002",
                        "user-002",           // customerId
                        "user-003",           // waiterId
                        "table-002",
                        "loc-001",
                        4,
                        "2026-03-01T14:00:00Z",
                        "2026-03-01T15:30:00Z",
                        "Reserved",
                        false,
                        "WAITER",
                        now
                ),
                // Анонимная бронь от Visitor
                new Reservation(
                        "res-003",
                        null,                 // customerId — null т.к. anonymous
                        "user-004",           // waiterId
                        "table-003",
                        "loc-002",
                        3,
                        "2026-03-02T18:00:00Z",
                        "2026-03-02T19:30:00Z",
                        "Finished",
                        true,                 // isAnonymous
                        "WAITER",
                        now
                ),
                // Бронь со статусом InProgress
                new Reservation(
                        "res-004",
                        "user-001",
                        "user-003",
                        "table-001",
                        "loc-001",
                        2,
                        "2026-02-25T11:00:00Z",
                        "2026-02-25T12:30:00Z",
                        "InProgress",
                        false,
                        "CUSTOMER",
                        now
                )
        );

        for (Reservation res : reservations) {
            helper.putItem(TABLE_PREFIX + "-Reservations", helper.reservationToMap(res), "reservationId");
        }
    }

    private void seedOrders() {
        String now = Instant.now().toString();

        List<Order> orders = List.of(
                // Заказ к завершённой анонимной брони
                new Order(
                        "order-001",
                        "res-003",
                        "user-004",
                        List.of(
                                new DishItem("dish-001", "Fresh Strawberry Mint Salad",
                                        "Тарелка", 2, 12.0),
                                new DishItem("dish-002", "Grilled Salmon",
                                        "Тарелка", 3, 28.0)
                        ),
                        108.0,   // totalPrice: 2*12 + 3*28
                        "Closed",
                        now,
                        now
                ),
                // Открытый заказ к активной брони
                new Order(
                        "order-002",
                        "res-004",
                        "user-003",
                        List.of(
                                new DishItem("dish-002", "Grilled Salmon",
                                        "Тарелка", 1, 28.0),
                                new DishItem("dish-001", "Fresh Strawberry Mint Salad",
                                        "Тарелка", 1, 12.0)
                        ),
                        40.0,    // totalPrice: 1*28 + 1*12
                        "Open",
                        now,
                        null     // completedAt — null т.к. ещё открыт
                )
        );

        for (Order order : orders) {
            helper.putItem(TABLE_PREFIX + "-Orders", helper.orderToMap(order), "orderId");
        }
    }

    private void seedFeedback() {
        String now = Instant.now().toString();

        List<Feedback> feedbacks = List.of(
                // Фидбек на сервис от Customer
                new Feedback(
                        "feedback-001",
                        "res-003",
                        null,            // customerId — null т.к. anonymous
                        "SERVICE_QUALITY",
                        5,
                        "Great service, very attentive waiter!",
                        true,            // isAnonymous
                        true,            // isModerated — прошёл AI модерацию
                        now, now
                ),
                // Фидбек на кухню от Customer
                new Feedback(
                        "feedback-002",
                        "res-003",
                        null,
                        "CUISINE_EXPERIENCE",
                        4,
                        "Salmon was perfect, salad a bit sour",
                        true,
                        true,
                        now, now
                ),
                // Фидбек от зарегистрированного Customer
                new Feedback(
                        "feedback-003",
                        "res-002",
                        "user-002",
                        "SERVICE_QUALITY",
                        5,
                        null,            // comment — optional, может быть null
                        false,
                        true,
                        now, now
                ),
                // Фидбек без текста — только звёзды
                new Feedback(
                        "feedback-004",
                        "res-002",
                        "user-002",
                        "CUISINE_EXPERIENCE",
                        3,
                        null,
                        false,
                        true,
                        now, now
                )
        );

        for (Feedback fb : feedbacks) {
            helper.putItem(TABLE_PREFIX + "-Feedback", helper.feedbackToMap(fb), "feedbackId");
        }
    }




}
