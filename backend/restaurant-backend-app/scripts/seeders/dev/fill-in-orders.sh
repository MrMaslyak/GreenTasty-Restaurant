#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

# If the auth helper failed, stop the script immediately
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
    local DISHES_JSON=$5       # DynamoDB List Format: '[{"S": "Item1"}, {"S": "Item2"}]'
    local MINS_CREATED=$6      # Integer: When the order was placed
    local MINS_COMPLETED=$7    # Integer: When the order was closed (Leave empty if not closed)
    local TOTAL_PRICE=$8       # String/Decimal: The total price of the order

    # 1. Calculate the creation timestamp using timezone-aware Python
    local CREATED_AT=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINS_CREATED)).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding order $ORDER_ID for reservation $RESERVATION_ID ($STATUS) - Total: $TOTAL_PRICE..."

    # 2. Build the core JSON payload including the new totalPrice field
    local ITEM_JSON="
        \"orderId\": {\"S\": \"$ORDER_ID\"},
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"waiterId\": {\"S\": \"$WAITER_ID\"},
        \"status\": {\"S\": \"$STATUS\"},
        \"totalPrice\": {\"N\": \"$TOTAL_PRICE\"},
        \"dishes\": {\"L\": $DISHES_JSON},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    # 3. Conditionally append completedAt if the order is Closed/Finished
    if [ -n "$MINS_COMPLETED" ]; then
        local COMPLETED_AT=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINS_COMPLETED)).strftime('%Y-%m-%dT%H:%M:%SZ'))")
        ITEM_JSON="$ITEM_JSON, \"completedAt\": {\"S\": \"$COMPLETED_AT\"}"
    fi

    # 4. Insert into DynamoDB
    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $ORDER_ID"
    fi
}

# ==========================================
# Populate Test Data (Mapped to Reservations)
# ==========================================

# Format: add_order <orderId> <resId> <waiterId> <status> <dishes_json> <mins_created> <mins_completed> <totalPrice>

echo "--- Waiter 1 Orders ---"
# res-102 (Started 30 mins ago, InProgress)
# Dishes: Ribeye Steak, Red Wine, Tiramisu
add_order "ord-001" "res-102" "waiter1@restaurant.com" "Served" '[{"S": "Ribeye Steak"}, {"S": "Red Wine"}, {"S": "Tiramisu"}]' "-25" "" "85.50"

echo "--- Waiter 2 Orders ---"
# res-104 (Started yesterday, Finished)
# Dishes: Grilled Salmon, Caesar Salad, Sparkling Water
add_order "ord-002" "res-104" "waiter2@restaurant.com" "Closed" '[{"S": "Grilled Salmon"}, {"S": "Caesar Salad"}, {"S": "Sparkling Water"}]' "-1430" "-1360" "42.00"

echo "--- Waiter 3 Orders ---"
# res-106 (Started 10 mins ago, InProgress)
# Dishes: Mushroom Risotto, Garlic Bread, Iced Tea
add_order "ord-003" "res-106" "waiter3@restaurant.com" "Open" '[{"S": "Mushroom Risotto"}, {"S": "Garlic Bread"}, {"S": "Iced Tea"}]' "-5" "" "28.75"