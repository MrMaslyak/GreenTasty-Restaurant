#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Reservations"

echo "Adding reservations to $TABLE_NAME..."

snap_time() {
    local OFFSET=$1
    python3 -c "
from datetime import datetime, timedelta, timezone
dt = datetime.now(timezone.utc) + timedelta(minutes=$OFFSET)
snapped = dt.replace(minute=(dt.minute // 15) * 15, second=0, microsecond=0)
print(snapped.strftime('%Y-%m-%dT%H:%M:%SZ'))
"
}

add_reservation() {
    local RESERVATION_ID=$1
    local CUSTOMER_ID=$2
    local WAITER_ID=$3
    local TABLE_ID=$4
    local LOCATION_ID=$5
    local GUESTS_COUNT=$6
    local MINUTES_OFFSET=$7
    local STATUS=$8
    local IS_ANONYMOUS=$9
    local CREATED_BY=${10}

    local START_TIME=$(snap_time $MINUTES_OFFSET)
    local END_TIME=$(snap_time $(($MINUTES_OFFSET + 90)))
    local CREATED_AT=$(snap_time 0)

    echo "  -> $RESERVATION_ID | $TABLE_ID | $STATUS..."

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

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $RESERVATION_ID"
}

# Format: add_reservation <resId> <customerId> <waiterId> <tableId> <locationId> <guests> <timeOffset> <status> <isAnonymous> <createdBy>

echo "--- Location 1: 48 Rustaveli Avenue ---"
add_reservation "res-101" "alice.johnson@example.com"  "waiter1@restaurant.com" "tbl-001" "loc-001" "3" "1440"   "Reserved"   false "Customer"
add_reservation "res-102" ""                            "waiter1@restaurant.com" "tbl-001" "loc-001" "2" "-30"    "InProgress" true  "Waiter"
add_reservation "res-103" "bob.smith@example.com"      "waiter2@restaurant.com" "tbl-002" "loc-001" "4" "2880"   "Reserved"   false "Customer"
add_reservation "res-104" "carol.williams@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "2" "-1440"  "Finished"   false "Customer"
add_reservation "res-105" "david.brown@example.com"    "waiter1@restaurant.com" "tbl-003" "loc-001" "1" "4320"   "Reserved"   false "Customer"
add_reservation "res-106" ""                            "waiter2@restaurant.com" "tbl-003" "loc-001" "3" "-2880"  "Finished"   true  "Waiter"
add_reservation "res-107" "emma.jones@example.com"     "waiter1@restaurant.com" "tbl-004" "loc-001" "2" "180"    "Reserved"   false "Customer"

echo "--- Location 2: 14 Baratashvili Street ---"
add_reservation "res-201" "frank.garcia@example.com"   "waiter3@restaurant.com" "tbl-005" "loc-002" "2" "1440"   "Reserved"   false "Customer"
add_reservation "res-202" "grace.martinez@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "4" "-1440"  "Finished"   false "Customer"
add_reservation "res-203" ""                            "waiter4@restaurant.com" "tbl-006" "loc-002" "3" "-20"    "InProgress" true  "Waiter"
add_reservation "res-204" "henry.davis@example.com"    "waiter4@restaurant.com" "tbl-006" "loc-002" "5" "2880"   "Reserved"   false "Customer"
add_reservation "res-205" "isabelle.wilson@example.com""waiter3@restaurant.com" "tbl-007" "loc-002" "2" "360"    "Reserved"   false "Customer"
add_reservation "res-206" "james.taylor@example.com"   "waiter4@restaurant.com" "tbl-007" "loc-002" "1" "-2880"  "Finished"   false "Customer"
add_reservation "res-207" "kate.anderson@example.com"  "waiter3@restaurant.com" "tbl-008" "loc-002" "3" "1440"   "Reserved"   false "Customer"

echo "--- Location 3: 9 Abashidze Street ---"
add_reservation "res-301" "liam.thomas@example.com"    "waiter5@restaurant.com" "tbl-009" "loc-003" "5" "180"    "Cancelled"  false "Customer"
add_reservation "res-302" "mia.jackson@example.com"    "waiter5@restaurant.com" "tbl-009" "loc-003" "2" "-10"    "InProgress" false "Waiter"
add_reservation "res-303" "noah.white@example.com"     "waiter6@restaurant.com" "tbl-010" "loc-003" "4" "1440"   "Reserved"   false "Customer"
add_reservation "res-304" ""                            "waiter6@restaurant.com" "tbl-010" "loc-003" "3" "-1440"  "Finished"   true  "Waiter"
add_reservation "res-305" "olivia.harris@example.com"  "waiter5@restaurant.com" "tbl-011" "loc-003" "2" "4320"   "Reserved"   false "Customer"
add_reservation "res-306" "paul.martin@example.com"    "waiter6@restaurant.com" "tbl-011" "loc-003" "1" "-2880"  "Finished"   false "Customer"
add_reservation "res-307" "quinn.thompson@example.com" "waiter5@restaurant.com" "tbl-012" "loc-003" "3" "720"    "Reserved"   false "Customer"

echo "--- Location 4: 22 Chavchavadze Avenue ---"
add_reservation "res-401" "rachel.moore@example.com"   "waiter7@restaurant.com" "tbl-013" "loc-004" "2" "1440"   "Reserved"   false "Customer"
add_reservation "res-402" "sam.lee@example.com"        "waiter7@restaurant.com" "tbl-013" "loc-004" "4" "-1440"  "Finished"   false "Customer"
add_reservation "res-403" ""                            "waiter7@restaurant.com" "tbl-014" "loc-004" "3" "-15"    "InProgress" true  "Waiter"
add_reservation "res-404" "tina.clark@example.com"     "waiter7@restaurant.com" "tbl-014" "loc-004" "2" "2880"   "Reserved"   false "Customer"
add_reservation "res-405" "uma.lewis@example.com"      "waiter7@restaurant.com" "tbl-015" "loc-004" "5" "360"    "Cancelled"  false "Customer"
add_reservation "res-406" "alice.johnson@example.com"  "waiter7@restaurant.com" "tbl-015" "loc-004" "2" "-2880"  "Finished"   false "Customer"

echo "--- Location 5: 7 Kostava Street ---"
add_reservation "res-501" "bob.smith@example.com"      "waiter8@restaurant.com" "tbl-016" "loc-005" "3" "1440"   "Reserved"   false "Customer"
add_reservation "res-502" ""                            "waiter8@restaurant.com" "tbl-016" "loc-005" "2" "-25"    "InProgress" true  "Waiter"
add_reservation "res-503" "carol.williams@example.com" "waiter8@restaurant.com" "tbl-017" "loc-005" "4" "2880"   "Reserved"   false "Customer"
add_reservation "res-504" "david.brown@example.com"    "waiter8@restaurant.com" "tbl-017" "loc-005" "1" "-1440"  "Finished"   false "Customer"
add_reservation "res-505" "emma.jones@example.com"     "waiter8@restaurant.com" "tbl-018" "loc-005" "2" "4320"   "Reserved"   false "Customer"

echo "--- Location 6: 33 Pekini Avenue ---"
add_reservation "res-601" "frank.garcia@example.com"   "waiter9@restaurant.com" "tbl-019" "loc-006" "4" "1440"   "Reserved"   false "Customer"
add_reservation "res-602" "grace.martinez@example.com" "waiter9@restaurant.com" "tbl-019" "loc-006" "2" "-1440"  "Finished"   false "Customer"
add_reservation "res-603" ""                            "waiter9@restaurant.com" "tbl-020" "loc-006" "3" "-10"    "InProgress" true  "Waiter"
add_reservation "res-604" "henry.davis@example.com"    "waiter9@restaurant.com" "tbl-020" "loc-006" "5" "2880"   "Reserved"   false "Customer"
add_reservation "res-605" "isabelle.wilson@example.com""waiter9@restaurant.com" "tbl-021" "loc-006" "2" "360"    "Cancelled"  false "Customer"
add_reservation "res-606" "james.taylor@example.com"   "waiter9@restaurant.com" "tbl-021" "loc-006" "1" "-2880"  "Finished"   false "Customer"

echo "Done! Total: 41 reservations added."