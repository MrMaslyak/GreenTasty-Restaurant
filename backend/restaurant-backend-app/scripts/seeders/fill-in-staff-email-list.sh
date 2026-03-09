#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Ensure this exactly matches the table name deployed by Syndicate
TABLE_NAME="dev-StaffEmailList"

echo "Adding staff to $TABLE_NAME..."

# Updated function to accept all required fields
add_staff_member() {
    local EMAIL=$1
    local ROLE=$2
    local LOCATION_ID=$3
    local ADDED_BY=$4

    # Generate current UTC timestamp equivalent to Java's Instant.now().toString()
    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding $EMAIL ($ROLE at $LOCATION_ID)..."

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{
            \"email\": {\"S\": \"$EMAIL\"},
            \"role\": {\"S\": \"$ROLE\"},
            \"locationId\": {\"S\": \"$LOCATION_ID\"},
            \"createdAt\": {\"S\": \"$CREATED_AT\"},
            \"addedBy\": {\"S\": \"$ADDED_BY\"}
        }" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $EMAIL"
    fi
}

# ==========================================
# Populate data exactly as defined in the Java List
# ==========================================

# Format: add_staff_member <email> <role> <locationId> <addedBy>
add_staff_member "waiter1@restaurant.com" "WAITER" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "waiter2@restaurant.com" "WAITER" "loc-002" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "waiter3@restaurant.com" "WAITER" "loc-003" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "admin1@restaurant.com" "ADMIN" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "waiter@example.com" "WAITER" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "admin@example.com" "ADMIN" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "doNotTakeThisEmailForWaiter@example.com" "WAITER" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
add_staff_member "doNotTakeThisEmailForAdmin@example.com" "ADMIN" "loc-001" "a1b2c3d4-e5f6-7890-abcd-ef1234567890"

# Add any additional test cases below...