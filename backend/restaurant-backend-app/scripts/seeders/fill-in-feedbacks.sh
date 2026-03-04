#!/bin/bash

# Ensure this exactly matches the table name deployed by Syndicate
TABLE_NAME="dev-Feedback"

echo "Adding feedbacks to $TABLE_NAME..."

add_feedback() {
    local FEEDBACK_ID=$1
    local RESERVATION_ID=$2
    local CUSTOMER_ID=$3
    local TYPE=$4
    local RATING=$5
    local COMMENT=$6
    local IS_ANONYMOUS=$7
    local IS_MODERATED=$8

    # Generate current UTC timestamp
    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding feedback $FEEDBACK_ID (Rating: $RATING, Type: $TYPE)..."

    # 1. Build the core JSON payload with required fields
    local ITEM_JSON="
        \"feedbackId\": {\"S\": \"$FEEDBACK_ID\"},
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"type\": {\"S\": \"$TYPE\"},
        \"rating\": {\"N\": \"$RATING\"},
        \"isAnonymous\": {\"BOOL\": $IS_ANONYMOUS},
        \"isModerated\": {\"BOOL\": $IS_MODERATED},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    # 2. Conditionally append optional fields
    # Only add customerId if the user is NOT anonymous and an ID was provided
    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$CUSTOMER_ID" ]; then
        ITEM_JSON="$ITEM_JSON, \"customerId\": {\"S\": \"$CUSTOMER_ID\"}"
    fi

    # Only add comment if it is not an empty string
    if [ -n "$COMMENT" ]; then
        ITEM_JSON="$ITEM_JSON, \"comment\": {\"S\": \"$COMMENT\"}"
    fi

    # 3. Execute the AWS CLI command, wrapping the finalized string in brackets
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
# ==========================================

# Format: add_feedback <feedbackId> <reservationId> <customerId> <type> <rating> <comment> <isAnonymous> <isModerated>

# 1. Standard verified user feedback (Great service)
add_feedback "fb-001" "res-101" "john@example.com" "service" "5" "The waiter was fantastic and very attentive!" false true

# 2. Anonymous feedback (No customer ID, no comment, average food)
add_feedback "fb-002" "res-102" "" "cuisine" "3" "" true true

# 3. Verified user, negative feedback, flagged by AI moderation (Pending review)
add_feedback "fb-003" "res-103" "jane@example.com" "service" "1" "The waiter was so slow and impolite!" false false

# 4. Anonymous glowing review for food
add_feedback "fb-004" "res-104" "" "cuisine" "5" "Best lava cake I have ever had!" true true