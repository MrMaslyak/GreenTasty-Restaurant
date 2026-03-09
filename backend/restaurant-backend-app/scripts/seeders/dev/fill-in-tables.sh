#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Ensure this exactly matches the table name deployed by Syndicate
TABLE_NAME="dev-Tables"

echo "Adding restaurant tables to $TABLE_NAME..."

# Function to handle the DynamoDB data types
add_table() {
    local TABLE_ID=$1
    local LOCATION_ID=$2
    local TABLE_NUMBER=$3
    local CAPACITY=$4
    local WAITER_ID=$5

    echo "  -> Adding Table #$TABLE_NUMBER to location $LOCATION_ID..."

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{
            \"tableId\": {\"S\": \"$TABLE_ID\"},
            \"locationId\": {\"S\": \"$LOCATION_ID\"},
            \"tableNumber\": {\"N\": \"$TABLE_NUMBER\"},
            \"capacity\": {\"N\": \"$CAPACITY\"},
            \"waiterId\": {\"S\": \"$WAITER_ID\"}
        }" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $TABLE_ID"
    fi
}

# ==========================================
# Populate test data
# ==========================================

# Format: add_table <tableId> <locationId> <tableNumber> <capacity> <waiterId>

# Tables for Location 1 (assigned to waiter 1)
add_table "tbl-001" "loc-001" "1" "4" "waiter1@restaurant.com"
add_table "tbl-003" "loc-001" "2" "2" "waiter1@restaurant.com"
# Free table — no reservations attached
add_table "tbl-007" "loc-001" "3" "6" "waiter1@restaurant.com"

# Tables for Location 2 (assigned to waiter 2)
add_table "tbl-002" "loc-002" "1" "2" "waiter2@restaurant.com"
add_table "tbl-004" "loc-002" "2" "3" "waiter2@restaurant.com"

# Tables for Location 3 (assigned to waiter 3)
add_table "tbl-005" "loc-003" "1" "5" "waiter3@restaurant.com"
add_table "tbl-006" "loc-003" "2" "2" "waiter3@restaurant.com"

