#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Orders"

echo "Adding orders to $TABLE_NAME..."

add_order() {
    local ORDER_ID=$1
    local RESERVATION_ID=$2
    local WAITER_ID=$3
    local STATUS=$4
    local DISHES_JSON=$5
    local MINS_CREATED=$6
    local MINS_COMPLETED=$7
    local TOTAL_PRICE=$8

    local CREATED_AT=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINS_CREATED)).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> $ORDER_ID | $RESERVATION_ID | $STATUS | \$$TOTAL_PRICE..."

    local ITEM_JSON="
        \"orderId\": {\"S\": \"$ORDER_ID\"},
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"waiterId\": {\"S\": \"$WAITER_ID\"},
        \"status\": {\"S\": \"$STATUS\"},
        \"totalPrice\": {\"N\": \"$TOTAL_PRICE\"},
        \"dishes\": {\"L\": $DISHES_JSON},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    if [ -n "$MINS_COMPLETED" ]; then
        local COMPLETED_AT=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINS_COMPLETED)).strftime('%Y-%m-%dT%H:%M:%SZ'))")
        ITEM_JSON="$ITEM_JSON, \"completedAt\": {\"S\": \"$COMPLETED_AT\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $ORDER_ID"
}

# Format: add_order <orderId> <resId> <waiterId> <status> <dishes_json> <mins_created> <mins_completed> <totalPrice>

echo "--- Location 1: Rustaveli Avenue ---"
add_order "ord-101" "res-102" "waiter1@restaurant.com" "Served" '[{"S": "Ribeye Steak"}, {"S": "Red Wine"}, {"S": "Tiramisu"}]'               "-25"   ""      "85.50"
add_order "ord-102" "res-104" "waiter2@restaurant.com" "Closed" '[{"S": "Grilled Salmon"}, {"S": "Caesar Salad"}, {"S": "Sparkling Water"}]'   "-1430" "-1360" "42.00"
add_order "ord-103" "res-101" "waiter1@restaurant.com" "Open"   '[{"S": "Margherita Pizza"}, {"S": "Lemonade"}]'                               "-5"    ""      "24.00"
add_order "ord-104" "res-106" "waiter2@restaurant.com" "Closed" '[{"S": "Beef Burger"}, {"S": "French Fries"}, {"S": "Cola"}]'                 "-2870" "-2800" "31.50"
add_order "ord-105" "res-107" "waiter1@restaurant.com" "Open"   '[{"S": "Chicken Wrap"}, {"S": "Green Tea"}, {"S": "Cheesecake"}]'             "-10"   ""      "29.75"

echo "--- Location 2: Baratashvili Street ---"
add_order "ord-201" "res-203" "waiter4@restaurant.com" "Served" '[{"S": "Mushroom Risotto"}, {"S": "Garlic Bread"}, {"S": "Iced Tea"}]'        "-20"   ""      "28.75"
add_order "ord-202" "res-202" "waiter3@restaurant.com" "Closed" '[{"S": "Pasta Carbonara"}, {"S": "White Wine"}, {"S": "Panna Cotta"}]'        "-1430" "-1355" "54.00"
add_order "ord-203" "res-206" "waiter3@restaurant.com" "Closed" '[{"S": "Lamb Chops"}, {"S": "Mashed Potatoes"}, {"S": "Red Wine"}]'           "-2870" "-2790" "78.00"
add_order "ord-204" "res-201" "waiter3@restaurant.com" "Open"   '[{"S": "Greek Salad"}, {"S": "Hummus"}, {"S": "Pita Bread"}]'                 "-8"    ""      "19.50"
add_order "ord-205" "res-207" "waiter4@restaurant.com" "Open"   '[{"S": "Vegetable Curry"}, {"S": "Naan Bread"}, {"S": "Mango Lassi"}]'        "-12"   ""      "33.25"

echo "--- Location 3: Abashidze Street ---"
add_order "ord-301" "res-302" "waiter5@restaurant.com" "Served" '[{"S": "Tom Yum Soup"}, {"S": "Pad Thai"}, {"S": "Coconut Water"}]'           "-10"   ""      "37.00"
add_order "ord-302" "res-304" "waiter6@restaurant.com" "Closed" '[{"S": "BBQ Ribs"}, {"S": "Coleslaw"}, {"S": "Beer"}]'                       "-1425" "-1345" "65.50"
add_order "ord-303" "res-306" "waiter6@restaurant.com" "Closed" '[{"S": "Seafood Paella"}, {"S": "White Wine"}, {"S": "Creme Brulee"}]'        "-2865" "-2780" "92.00"
add_order "ord-304" "res-303" "waiter5@restaurant.com" "Open"   '[{"S": "Caesar Salad"}, {"S": "Grilled Chicken"}, {"S": "Orange Juice"}]'     "-15"   ""      "26.50"
add_order "ord-305" "res-307" "waiter5@restaurant.com" "Open"   '[{"S": "Sushi Platter"}, {"S": "Miso Soup"}, {"S": "Green Tea"}]'             "-7"    ""      "48.00"

echo "--- Location 4: Chavchavadze Avenue ---"
add_order "ord-401" "res-403" "waiter7@restaurant.com" "Served" '[{"S": "Club Sandwich"}, {"S": "Sweet Potato Fries"}, {"S": "Lemonade"}]'     "-15"   ""      "22.75"
add_order "ord-402" "res-402" "waiter7@restaurant.com" "Closed" '[{"S": "Duck Confit"}, {"S": "Roasted Vegetables"}, {"S": "Red Wine"}]'       "-1440" "-1360" "88.00"
add_order "ord-403" "res-406" "waiter7@restaurant.com" "Closed" '[{"S": "Eggs Benedict"}, {"S": "Croissant"}, {"S": "Coffee"}]'                "-2880" "-2810" "18.50"
add_order "ord-404" "res-401" "waiter7@restaurant.com" "Open"   '[{"S": "Beef Tacos"}, {"S": "Guacamole"}, {"S": "Margarita"}]'                "-5"    ""      "41.00"

echo "--- Location 5: Kostava Street ---"
add_order "ord-501" "res-502" "waiter8@restaurant.com" "Served" '[{"S": "Truffle Pasta"}, {"S": "Bruschetta"}, {"S": "Sparkling Water"}]'      "-25"   ""      "52.50"
add_order "ord-502" "res-504" "waiter8@restaurant.com" "Closed" '[{"S": "Fish and Chips"}, {"S": "Tartar Sauce"}, {"S": "Beer"}]'              "-1435" "-1360" "34.00"
add_order "ord-503" "res-501" "waiter8@restaurant.com" "Open"   '[{"S": "Avocado Toast"}, {"S": "Poached Eggs"}, {"S": "Fresh Juice"}]'        "-10"   ""      "21.00"
add_order "ord-504" "res-505" "waiter8@restaurant.com" "Open"   '[{"S": "Steak Salad"}, {"S": "Garlic Bread"}, {"S": "Iced Coffee"}]'          "-6"    ""      "38.75"

echo "--- Location 6: Pekini Avenue ---"
add_order "ord-601" "res-603" "waiter9@restaurant.com" "Served" '[{"S": "Khinkali"}, {"S": "Lobiani"}, {"S": "Borjomi"}]'                      "-10"   ""      "27.00"
add_order "ord-602" "res-602" "waiter9@restaurant.com" "Closed" '[{"S": "Mtsvadi"}, {"S": "Tkemali Sauce"}, {"S": "Georgian Wine"}]'           "-1430" "-1350" "61.00"
add_order "ord-603" "res-606" "waiter9@restaurant.com" "Closed" '[{"S": "Adjarian Khachapuri"}, {"S": "Pkhali"}, {"S": "Tarragon Lemonade"}]'  "-2870" "-2795" "44.50"
add_order "ord-604" "res-601" "waiter9@restaurant.com" "Open"   '[{"S": "Chakapuli"}, {"S": "Shotis Puri"}, {"S": "Matsoni"}]'                 "-8"    ""      "35.00"
add_order "ord-605" "res-604" "waiter9@restaurant.com" "Open"   '[{"S": "Ostri"}, {"S": "Churchkhela"}, {"S": "Mineral Water"}]'               "-3"    ""      "29.50"

echo "Done! Total: 29 orders added."