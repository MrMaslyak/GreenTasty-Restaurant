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
add_reservation "res-101" "alice.johnson@example.com"  "waiter1@restaurant.com" "tbl-001" "loc-001" "3" "1440"   "RESERVED"   false "Customer"
add_reservation "res-102" ""                            "waiter1@restaurant.com" "tbl-001" "loc-001" "2" "-30"    "IN_PROGRESS" true  "Waiter"
add_reservation "res-103" "bob.smith@example.com"      "waiter2@restaurant.com" "tbl-002" "loc-001" "4" "2880"   "RESERVED"   false "Customer"
add_reservation "res-104" "carol.williams@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "2" "-1440"  "FINISHED"   false "Customer"
add_reservation "res-105" "david.brown@example.com"    "waiter1@restaurant.com" "tbl-003" "loc-001" "1" "4320"   "RESERVED"   false "Customer"
add_reservation "res-106" ""                            "waiter2@restaurant.com" "tbl-003" "loc-001" "3" "-2880"  "FINISHED"   true  "Waiter"
add_reservation "res-107" "emma.jones@example.com"     "waiter1@restaurant.com" "tbl-004" "loc-001" "2" "180"    "RESERVED"   false "Customer"
add_reservation "res-401" "rachel.moore@example.com"   "waiter1@restaurant.com" "tbl-013" "loc-001" "2" "1440"   "RESERVED"   false "Customer"
add_reservation "res-402" "sam.lee@example.com"        "waiter2@restaurant.com" "tbl-013" "loc-001" "4" "-1440"  "FINISHED"   false "Customer"
add_reservation "res-403" ""                            "waiter1@restaurant.com" "tbl-014" "loc-001" "3" "-15"    "IN_PROGRESS" true  "Waiter"
add_reservation "res-404" "tina.clark@example.com"     "waiter2@restaurant.com" "tbl-014" "loc-001" "2" "2880"   "RESERVED"   false "Customer"
add_reservation "res-405" "uma.lewis@example.com"      "waiter1@restaurant.com" "tbl-015" "loc-001" "5" "360"    "CANCELED"  false "Customer"
add_reservation "res-406" "alice.johnson@example.com"  "waiter2@restaurant.com" "tbl-015" "loc-001" "2" "-2880"  "FINISHED"   false "Customer"

echo "--- Location 2: 14 Baratashvili Street ---"
add_reservation "res-201" "frank.garcia@example.com"   "waiter3@restaurant.com" "tbl-005" "loc-002" "2" "1440"   "RESERVED"   false "Customer"
add_reservation "res-202" "grace.martinez@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "4" "-1440"  "FINISHED"   false "Customer"
add_reservation "res-203" ""                            "waiter4@restaurant.com" "tbl-006" "loc-002" "3" "-20"    "IN_PROGRESS" true  "Waiter"
add_reservation "res-204" "henry.davis@example.com"    "waiter4@restaurant.com" "tbl-006" "loc-002" "5" "2880"   "RESERVED"   false "Customer"
add_reservation "res-205" "isabelle.wilson@example.com" "waiter3@restaurant.com" "tbl-007" "loc-002" "2" "360"    "RESERVED"   false "Customer"
add_reservation "res-206" "james.taylor@example.com"   "waiter4@restaurant.com" "tbl-007" "loc-002" "1" "-2880"  "FINISHED"   false "Customer"
add_reservation "res-207" "kate.anderson@example.com"  "waiter3@restaurant.com" "tbl-008" "loc-002" "3" "1440"   "RESERVED"   false "Customer"
add_reservation "res-501" "bob.smith@example.com"      "waiter3@restaurant.com" "tbl-016" "loc-002" "3" "1440"   "RESERVED"   false "Customer"
add_reservation "res-502" ""                            "waiter4@restaurant.com" "tbl-016" "loc-002" "2" "-25"    "IN_PROGRESS" true  "Waiter"
add_reservation "res-503" "carol.williams@example.com" "waiter3@restaurant.com" "tbl-017" "loc-002" "4" "2880"   "RESERVED"   false "Customer"
add_reservation "res-504" "david.brown@example.com"    "waiter4@restaurant.com" "tbl-017" "loc-002" "1" "-1440"  "FINISHED"   false "Customer"
add_reservation "res-505" "emma.jones@example.com"     "waiter3@restaurant.com" "tbl-018" "loc-002" "2" "4320"   "RESERVED"   false "Customer"

echo "--- Location 3: 9 Abashidze Street ---"
add_reservation "res-301" "liam.thomas@example.com"    "waiter5@restaurant.com" "tbl-009" "loc-003" "5" "180"    "CANCELED"  false "Customer"
add_reservation "res-302" "mia.jackson@example.com"    "waiter5@restaurant.com" "tbl-009" "loc-003" "2" "-10"    "IN_PROGRESS" false "Waiter"
add_reservation "res-303" "noah.white@example.com"     "waiter6@restaurant.com" "tbl-010" "loc-003" "4" "1440"   "RESERVED"   false "Customer"
add_reservation "res-304" ""                            "waiter6@restaurant.com" "tbl-010" "loc-003" "3" "-1440"  "FINISHED"   true  "Waiter"
add_reservation "res-305" "olivia.harris@example.com"  "waiter5@restaurant.com" "tbl-011" "loc-003" "2" "4320"   "RESERVED"   false "Customer"
add_reservation "res-306" "paul.martin@example.com"    "waiter6@restaurant.com" "tbl-011" "loc-003" "1" "-2880"  "FINISHED"   false "Customer"
add_reservation "res-307" "quinn.thompson@example.com" "waiter5@restaurant.com" "tbl-012" "loc-003" "3" "720"    "RESERVED"   false "Customer"
add_reservation "res-601" "frank.garcia@example.com"   "waiter5@restaurant.com" "tbl-019" "loc-003" "4" "1440"   "RESERVED"   false "Customer"
add_reservation "res-602" "grace.martinez@example.com" "waiter6@restaurant.com" "tbl-019" "loc-003" "2" "-1440"  "FINISHED"   false "Customer"
add_reservation "res-603" ""                            "waiter5@restaurant.com" "tbl-020" "loc-003" "3" "-10"    "IN_PROGRESS" true  "Waiter"
add_reservation "res-604" "henry.davis@example.com"    "waiter6@restaurant.com" "tbl-020" "loc-003" "5" "2880"   "RESERVED"   false "Customer"
add_reservation "res-605" "isabelle.wilson@example.com" "waiter5@restaurant.com" "tbl-021" "loc-003" "2" "360"    "CANCELED"  false "Customer"
add_reservation "res-606" "james.taylor@example.com"   "waiter6@restaurant.com" "tbl-021" "loc-003" "1" "-2880"  "FINISHED"   false "Customer"

echo "--- Location 1 Reservations ---"
add_reservation "res-109" "sophie.miller@example.com" "waiter1@restaurant.com" "tbl-001" "loc-001" "2" "-1440" "FINISHED" "false" "Customer"
add_reservation "res-110" "ethan.evans@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "4" "-2880" "FINISHED" "false" "Customer"
add_reservation "res-111" "lucas.walker@example.com" "waiter1@restaurant.com" "tbl-003" "loc-001" "3" "-4320" "FINISHED" "false" "Customer"
add_reservation "res-112" "ella.young@example.com" "waiter2@restaurant.com" "tbl-004" "loc-001" "2" "-5760" "FINISHED" "false" "Customer"
add_reservation "res-113" "mason.king@example.com" "waiter1@restaurant.com" "tbl-001" "loc-001" "5" "-7200" "FINISHED" "false" "Customer"
add_reservation "res-114" "ava.scott@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "2" "-8640" "FINISHED" "false" "Customer"
add_reservation "res-115" "jack.green@example.com" "waiter1@restaurant.com" "tbl-003" "loc-001" "4" "-10080" "FINISHED" "false" "Customer"
add_reservation "res-116" "chloe.baker@example.com" "waiter2@restaurant.com" "tbl-004" "loc-001" "3" "-11520" "FINISHED" "false" "Customer"
add_reservation "res-117" "benjamin.hill@example.com" "waiter1@restaurant.com" "tbl-001" "loc-001" "2" "-12960" "FINISHED" "false" "Customer"
add_reservation "res-118" "grace.adams@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "4" "-14400" "FINISHED" "false" "Customer"
add_reservation "res-119" "matthew.nelson@example.com" "waiter1@restaurant.com" "tbl-003" "loc-001" "3" "-15840" "FINISHED" "false" "Customer"
add_reservation "res-120" "zoe.carter@example.com" "waiter2@restaurant.com" "tbl-004" "loc-001" "2" "-17280" "FINISHED" "false" "Customer"
add_reservation "res-121" "oliver.mitchell@example.com" "waiter1@restaurant.com" "tbl-001" "loc-001" "5" "-18720" "FINISHED" "false" "Customer"
add_reservation "res-122" "lily.perez@example.com" "waiter2@restaurant.com" "tbl-002" "loc-001" "2" "-20160" "FINISHED" "false" "Customer"

echo "--- Location 2 Reservations ---"
add_reservation "res-209" "daniel.roberts@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "3" "-1440" "FINISHED" "false" "Customer"
add_reservation "res-210" "mia.turner@example.com" "waiter4@restaurant.com" "tbl-006" "loc-002" "2" "-2880" "FINISHED" "false" "Customer"
add_reservation "res-211" "logan.phillips@example.com" "waiter3@restaurant.com" "tbl-007" "loc-002" "4" "-4320" "FINISHED" "false" "Customer"
add_reservation "res-212" "harper.campbell@example.com" "waiter4@restaurant.com" "tbl-008" "loc-002" "2" "-5760" "FINISHED" "false" "Customer"
add_reservation "res-213" "elijah.parker@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "5" "-7200" "FINISHED" "false" "Customer"
add_reservation "res-214" "emily.edwards@example.com" "waiter4@restaurant.com" "tbl-006" "loc-002" "3" "-8640" "FINISHED" "false" "Customer"
add_reservation "res-215" "aiden.collins@example.com" "waiter3@restaurant.com" "tbl-007" "loc-002" "2" "-10080" "FINISHED" "false" "Customer"
add_reservation "res-216" "charlotte.stewart@example.com" "waiter4@restaurant.com" "tbl-008" "loc-002" "4" "-11520" "FINISHED" "false" "Customer"
add_reservation "res-217" "william.morris@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "2" "-12960" "FINISHED" "false" "Customer"
add_reservation "res-218" "sofia.murphy@example.com" "waiter4@restaurant.com" "tbl-006" "loc-002" "5" "-14400" "FINISHED" "false" "Customer"
add_reservation "res-219" "james.cook@example.com" "waiter3@restaurant.com" "tbl-007" "loc-002" "3" "-15840" "FINISHED" "false" "Customer"
add_reservation "res-220" "amelia.bell@example.com" "waiter4@restaurant.com" "tbl-008" "loc-002" "2" "-17280" "FINISHED" "false" "Customer"
add_reservation "res-221" "henry.ward@example.com" "waiter3@restaurant.com" "tbl-005" "loc-002" "4" "-18720" "FINISHED" "false" "Customer"
add_reservation "res-222" "isabella.watson@example.com" "waiter4@restaurant.com" "tbl-006" "loc-002" "2" "-20160" "FINISHED" "false" "Customer"

echo "--- Location 3 Reservations ---"
add_reservation "res-309" "alexander.brooks@example.com" "waiter5@restaurant.com" "tbl-009" "loc-003" "2" "-1440" "FINISHED" "false" "Customer"
add_reservation "res-310" "madison.kelly@example.com" "waiter6@restaurant.com" "tbl-010" "loc-003" "4" "-2880" "FINISHED" "false" "Customer"
add_reservation "res-311" "sebastian.reed@example.com" "waiter5@restaurant.com" "tbl-011" "loc-003" "3" "-4320" "FINISHED" "false" "Customer"
add_reservation "res-312" "scarlett.howard@example.com" "waiter6@restaurant.com" "tbl-012" "loc-003" "2" "-5760" "FINISHED" "false" "Customer"
add_reservation "res-313" "david.peterson@example.com" "waiter5@restaurant.com" "tbl-009" "loc-003" "5" "-7200" "FINISHED" "false" "Customer"
add_reservation "res-314" "victoria.cooper@example.com" "waiter6@restaurant.com" "tbl-010" "loc-003" "2" "-8640" "FINISHED" "false" "Customer"
add_reservation "res-315" "joseph.richardson@example.com" "waiter5@restaurant.com" "tbl-011" "loc-003" "4" "-10080" "FINISHED" "false" "Customer"
add_reservation "res-316" "penelope.bailey@example.com" "waiter6@restaurant.com" "tbl-012" "loc-003" "3" "-11520" "FINISHED" "false" "Customer"
add_reservation "res-317" "samuel.morgan@example.com" "waiter5@restaurant.com" "tbl-009" "loc-003" "2" "-12960" "FINISHED" "false" "Customer"
add_reservation "res-318" "layla.wright@example.com" "waiter6@restaurant.com" "tbl-010" "loc-003" "4" "-14400" "FINISHED" "false" "Customer"
add_reservation "res-319" "owen.harris@example.com" "waiter5@restaurant.com" "tbl-011" "loc-003" "3" "-15840" "FINISHED" "false" "Customer"
add_reservation "res-320" "aria.wood@example.com" "waiter6@restaurant.com" "tbl-012" "loc-003" "2" "-17280" "FINISHED" "false" "Customer"
add_reservation "res-321" "wyatt.bennett@example.com" "waiter5@restaurant.com" "tbl-009" "loc-003" "5" "-18720" "FINISHED" "false" "Customer"
add_reservation "res-322" "hazel.gray@example.com" "waiter6@restaurant.com" "tbl-010" "loc-003" "2" "-20160" "FINISHED" "false" "Customer"

echo "Done! Total: 80 reservations added."