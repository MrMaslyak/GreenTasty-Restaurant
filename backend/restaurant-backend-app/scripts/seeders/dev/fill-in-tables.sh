#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Tables"

echo "Adding restaurant tables to $TABLE_NAME..."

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

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $TABLE_ID"
}

# ==========================================
# loc-001 — 48 Rustaveli Avenue (waiter1, waiter2)
# ==========================================
echo "--- Location 1: 48 Rustaveli Avenue ---"
add_table "tbl-001" "loc-001" "1" "4" "waiter1@restaurant.com"
add_table "tbl-002" "loc-001" "2" "2" "waiter1@restaurant.com"
add_table "tbl-003" "loc-001" "3" "6" "waiter2@restaurant.com"
add_table "tbl-004" "loc-001" "4" "3" "waiter2@restaurant.com"
add_table "tbl-005" "loc-001" "5" "8" "waiter2@restaurant.com"

# ==========================================
# loc-002 — 14 Baratashvili Street (waiter3, waiter4)
# ==========================================
echo "--- Location 2: 14 Baratashvili Street ---"
add_table "tbl-006" "loc-002" "1" "2" "waiter3@restaurant.com"
add_table "tbl-007" "loc-002" "2" "4" "waiter3@restaurant.com"
add_table "tbl-008" "loc-002" "3" "3" "waiter4@restaurant.com"
add_table "tbl-009" "loc-002" "4" "6" "waiter4@restaurant.com"
add_table "tbl-010" "loc-002" "5" "8" "waiter4@restaurant.com"

# ==========================================
# loc-003 — 9 Abashidze Street (waiter5, waiter6)
# ==========================================
echo "--- Location 3: 9 Abashidze Street ---"
add_table "tbl-011" "loc-003" "1" "5" "waiter5@restaurant.com"
add_table "tbl-012" "loc-003" "2" "2" "waiter5@restaurant.com"
add_table "tbl-013" "loc-003" "3" "4" "waiter6@restaurant.com"
add_table "tbl-014" "loc-003" "4" "3" "waiter6@restaurant.com"
add_table "tbl-015" "loc-003" "5" "6" "waiter6@restaurant.com"

# ==========================================
# loc-004 — 22 Chavchavadze Avenue (waiter7)
# ==========================================
echo "--- Location 4: 22 Chavchavadze Avenue ---"
add_table "tbl-016" "loc-004" "1" "2" "waiter7@restaurant.com"
add_table "tbl-017" "loc-004" "2" "4" "waiter7@restaurant.com"
add_table "tbl-018" "loc-004" "3" "3" "waiter7@restaurant.com"
add_table "tbl-019" "loc-004" "4" "6" "waiter7@restaurant.com"
add_table "tbl-020" "loc-004" "5" "5" "waiter7@restaurant.com"

# ==========================================
# loc-005 — 7 Kostava Street (waiter8)
# ==========================================
echo "--- Location 5: 7 Kostava Street ---"
add_table "tbl-021" "loc-005" "1" "2" "waiter8@restaurant.com"
add_table "tbl-022" "loc-005" "2" "3" "waiter8@restaurant.com"
add_table "tbl-023" "loc-005" "3" "4" "waiter8@restaurant.com"
add_table "tbl-024" "loc-005" "4" "6" "waiter8@restaurant.com"
add_table "tbl-025" "loc-005" "5" "8" "waiter8@restaurant.com"

# ==========================================
# loc-006 — 33 Pekini Avenue (waiter9)
# ==========================================
echo "--- Location 6: 33 Pekini Avenue ---"
add_table "tbl-026" "loc-006" "1" "4" "waiter9@restaurant.com"
add_table "tbl-027" "loc-006" "2" "2" "waiter9@restaurant.com"
add_table "tbl-028" "loc-006" "3" "6" "waiter9@restaurant.com"
add_table "tbl-029" "loc-006" "4" "3" "waiter9@restaurant.com"
add_table "tbl-030" "loc-006" "5" "5" "waiter9@restaurant.com"

echo "Done! Total: 30 tables added across 6 locations."