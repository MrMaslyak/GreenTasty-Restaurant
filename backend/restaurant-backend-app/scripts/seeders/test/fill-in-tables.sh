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
TABLE_NAME="test-Tables"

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
            \"itemType\": {\"S\": \"TABLE\"},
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

add_table "tbl-001" "loc-001" "1" "4" "waiter@example.com"

