#!/bin/bash

# 1. Dynamically find and source the auth helper script
source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="test-Feedback"

echo "Adding feedbacks to $TABLE_NAME..."

add_feedback() {
    local FEEDBACK_ID=$1
    local LOCATION_ID=$2
    local RATING=$3
    local COMMENT=$4
    local TYPE=$5
    local FIRST_NAME=$6
    local AVATAR_URL=$7
    local IS_ANONYMOUS=$8

    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding feedback $FEEDBACK_ID (Rating: $RATING, Type: $TYPE)..."

    # Build core JSON — matches insertFeedback() in integration test
    local ITEM_JSON="
        \"feedbackId\": {\"S\": \"$FEEDBACK_ID\"},
        \"locationId\": {\"S\": \"$LOCATION_ID\"},
        \"rating\": {\"N\": \"$RATING\"},
        \"comment\": {\"S\": \"$COMMENT\"},
        \"createdAt\": {\"S\": \"$CREATED_AT\"},
        \"type\": {\"S\": \"$TYPE\"},
        \"isAnonymous\": {\"BOOL\": $IS_ANONYMOUS}
    "

    # Only add firstName and avatarUrl if NOT anonymous (matches test logic)
    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$FIRST_NAME" ]; then
        ITEM_JSON="$ITEM_JSON, \"firstName\": {\"S\": \"$FIRST_NAME\"}, \"avatarUrl\": {\"S\": \"$AVATAR_URL\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $FEEDBACK_ID"
    fi
}

# ==========================================
# Populate Test Data
# Format: add_feedback <feedbackId> <locationId> <rating> <comment> <type> <firstName> <avatarUrl> <isAnonymous>
# ==========================================

echo "--- Location 1 (loc-001) ---"

# CUISINE_EXPERIENCE feedbacks (3 total — matches test assertions)
add_feedback "fb-cuisine-1" "loc-001" "5" "Excellent cuisine, loved every bite!"  "CUISINE_EXPERIENCE" "John"     "customers/customer_1.png" false
add_feedback "fb-cuisine-2" "loc-001" "4" "Good food, nice flavors"               "CUISINE_EXPERIENCE" "Jane"     "customers/customer_2.png" false
add_feedback "fb-cuisine-3" "loc-001" "3" "Average food, nothing special"         "CUISINE_EXPERIENCE" "Anonymous" ""                        true

# SERVICE_QUALITY feedbacks (2 total — matches test assertions)
add_feedback "fb-service-1" "loc-001" "5" "Very fast service, staff was helpful"  "SERVICE_QUALITY"    "Mike"     "customers/customer_3.png" false
add_feedback "fb-service-2" "loc-001" "2" "Slow service, waited too long"         "SERVICE_QUALITY"    "Sarah"    "customers/customer_1.png" false

echo "--- Location 2 (loc-002) ---"

# CUISINE_EXPERIENCE feedback (1 total — for filter by location test)
add_feedback "fb-other-loc" "loc-002" "5" "Great experience here"                 "CUISINE_EXPERIENCE" "Bob"      "customers/customer_2.png" false

echo ""
echo "✓ Done seeding feedbacks."