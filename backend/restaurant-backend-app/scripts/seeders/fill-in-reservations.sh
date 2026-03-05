#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Reservations"

echo "Adding reservations to $TABLE_NAME..."

add_reservation() {
    local RESERVATION_ID=$1
    local CUSTOMER_ID=$2
    local WAITER_ID=$3
    local TABLE_ID=$4
    local LOCATION_ID=$5
    local GUESTS_COUNT=$6
    local MINUTES_OFFSET=$7  # Changed to an integer (e.g., 1440 for 1 day, -30 for 30 mins)
    local STATUS=$8
    local IS_ANONYMOUS=$9
    local CREATED_BY=${10}

    # 1. Dynamically calculate timestamps using inline Python (Works on Ubuntu, Mac, and Windows)
    local START_TIME=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINUTES_OFFSET)).strftime('%Y-%m-%dT%H:%M:%SZ'))")
    local END_TIME=$(python3 -c "from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(minutes=$MINUTES_OFFSET + 90)).strftime('%Y-%m-%dT%H:%M:%SZ'))")
    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding reservation $RESERVATION_ID for table $TABLE_ID ($STATUS)..."

    local ITEM_JSON="
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"waiterId\": {\"S\": \"$WAITER_ID\"},
        \"tableId\": {\"S\": \"$TABLE_ID\"},
        \"locationId\": {\"S\": \"$LOCATION_ID\"},
        \"guestsCount\": {\"N\": \"$GUESTS_COUNT\"},
        \"startTime\": {\"S\": \"$START_TIME\"},
        \"endTime\": {\"S\": \"$END_TIME\"},
        \"status\": {\"S\": \"$STATUS\"},
        \"isAnonymous\": {\"BOOL\": $IS_ANONYMOUS},
        \"createdBy\": {\"S\": \"$CREATED_BY\"},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$CUSTOMER_ID" ]; then
        ITEM_JSON="$ITEM_JSON, \"customerId\": {\"S\": \"$CUSTOMER_ID\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $RESERVATION_ID"
    fi
}

# ==========================================
# Populate Test Data
# ==========================================

# Format: add_reservation <resId> <customerId> <waiterId> <tableId> <locationId> <guests> <timeOffset> <status> <isAnonymous> <createdBy>

echo "--- Location 1 (Waiter 1) ---"
# Table 1: 4 seats available
add_reservation "res-101" "jane@example.com" "waiter1@restaurant.com" "tbl-001" "loc-001" "3" "1440" "Reserved" false "Customer"
# Table 3: 2 seats available (Anonymous walk-in)
add_reservation "res-102" "" "waiter1@restaurant.com" "tbl-003" "loc-001" "2" "-30" "InProgress" true "Waiter"

echo "--- Location 2 (Waiter 2) ---"
# Table 2: 2 seats available
add_reservation "res-103" "john@restaurant.com" "waiter2@restaurant.com" "tbl-002" "loc-002" "2" "2880" "Reserved" false "Customer"
# Table 4: 3 seats available (Finished yesterday)
add_reservation "res-104" "customer1@restaurant.com" "waiter2@restaurant.com" "tbl-004" "loc-002" "1" "-1440" "Finished" false "Customer"

echo "--- Location 3 (Waiter 3) ---"
# Table 5: 5 seats available (Large party, cancelled)
add_reservation "res-105" "john@restaurant.com" "waiter3@restaurant.com" "tbl-005" "loc-003" "5" "180" "Cancelled" false "Customer"
# Table 6: 2 seats available (Active right now)
add_reservation "res-106" "customer2@restaurant.com" "waiter3@restaurant.com" "tbl-006" "loc-003" "2" "-10" "InProgress" false "Waiter"