#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-StaffEmailList"

echo "Adding staff to $TABLE_NAME..."

add_staff_member() {
    local EMAIL=$1
    local ROLE=$2
    local LOCATION_ID=$3
    local ADDED_BY=$4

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

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $EMAIL"
}

ADMIN_ID="a1b2c3d4-e5f6-7890-abcd-ef1234567890"

# ==========================================
# Admins
# ==========================================
echo "--- Admins ---"
add_staff_member "admin1@restaurant.com"  "ADMIN"  "loc-001" "$ADMIN_ID"
add_staff_member "admin2@restaurant.com"  "ADMIN"  "loc-002" "$ADMIN_ID"
add_staff_member "admin3@restaurant.com"  "ADMIN"  "loc-003" "$ADMIN_ID"
add_staff_member "admin4@restaurant.com"  "ADMIN"  "loc-004" "$ADMIN_ID"
add_staff_member "admin5@restaurant.com"  "ADMIN"  "loc-005" "$ADMIN_ID"
add_staff_member "admin6@restaurant.com"  "ADMIN"  "loc-006" "$ADMIN_ID"

# ==========================================
# Waiters — 1-2 per location (9 total across 6 locations)
# ==========================================
echo "--- Waiters ---"
# loc-001
add_staff_member "waiter1@restaurant.com" "WAITER" "loc-001" "$ADMIN_ID"
add_staff_member "waiter2@restaurant.com" "WAITER" "loc-001" "$ADMIN_ID"
# loc-002
add_staff_member "waiter3@restaurant.com" "WAITER" "loc-002" "$ADMIN_ID"
add_staff_member "waiter4@restaurant.com" "WAITER" "loc-002" "$ADMIN_ID"
# loc-003
add_staff_member "waiter5@restaurant.com" "WAITER" "loc-003" "$ADMIN_ID"
add_staff_member "waiter6@restaurant.com" "WAITER" "loc-003" "$ADMIN_ID"
# loc-004
add_staff_member "waiter7@restaurant.com" "WAITER" "loc-004" "$ADMIN_ID"
# loc-005
add_staff_member "waiter8@restaurant.com" "WAITER" "loc-005" "$ADMIN_ID"
# loc-006
add_staff_member "waiter9@restaurant.com" "WAITER" "loc-006" "$ADMIN_ID"

echo "Done! Total: 15 staff members added."