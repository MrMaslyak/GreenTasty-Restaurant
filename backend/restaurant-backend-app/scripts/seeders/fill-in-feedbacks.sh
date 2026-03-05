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
TABLE_NAME="dev-Feedback"

echo "Adding feedbacks to $TABLE_NAME..."

add_feedback() {
    local FEEDBACK_ID=$1
    local RESERVATION_ID=$2
    local LOCATION_ID=$3
    local FIRST_NAME=$4
    local LAST_NAME=$5
    local TYPE=$6
    local RATING=$7
    local COMMENT=$8
    local IS_ANONYMOUS=$9
    local IS_MODERATED=${10}

    # Generate current UTC timestamp using timezone-aware Python
    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding feedback $FEEDBACK_ID (Rating: $RATING, Type: $TYPE)..."

    # 1. Build the core JSON payload with required fields
    local ITEM_JSON="
        \"feedbackId\": {\"S\": \"$FEEDBACK_ID\"},
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"locationId\": {\"S\": \"$LOCATION_ID\"},
        \"type\": {\"S\": \"$TYPE\"},
        \"rating\": {\"N\": \"$RATING\"},
        \"isAnonymous\": {\"BOOL\": $IS_ANONYMOUS},
        \"isModerated\": {\"BOOL\": $IS_MODERATED},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    # 2. Conditionally append optional fields
    # Only add firstName and lastName if the user is NOT anonymous
    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$FIRST_NAME" ] && [ -n "$LAST_NAME" ]; then
        ITEM_JSON="$ITEM_JSON, \"firstName\": {\"S\": \"$FIRST_NAME\"}, \"lastName\": {\"S\": \"$LAST_NAME\"}"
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

# Format: add_feedback <feedbackId> <reservationId> <locationId> <firstName> <lastName> <type> <rating> <comment> <isAnonymous> <isModerated>

# 1. Standard verified user feedback (Great service)
add_feedback "fb-001" "res-101" "loc-001" "John" "Doe" "SERVICE_QUALITY" "5" "The waiter was fantastic and very attentive!" false true

## 2. Anonymous feedback (No names, no comment, average food)
#add_feedback "fb-002" "res-102" "loc-001" "" "" "CUISINE_EXPERIENCE" "3" "" true true
#
## 3. Verified user, good food, slight issue
#add_feedback "fb-005" "res-105" "loc-001" "Michael" "Brown" "CUISINE_EXPERIENCE" "4" "The steak was good, but slightly undercooked." false true
#
## 4. Anonymous feedback, bad service
#add_feedback "fb-006" "res-106" "loc-001" "" "" "SERVICE_QUALITY" "2" "Waited 30 minutes just to get the menu." true true
#
## 5. Verified user, perfect food
#add_feedback "fb-007" "res-107" "loc-001" "Emily" "Davis" "CUISINE_EXPERIENCE" "5" "Absolutely flawless dishes. The chef is amazing!" false true
#
#
## ==========================================
## FEEDBACKS FOR LOCATION 2: loc-002
## ==========================================
#
## 6. Verified user, negative feedback, flagged by AI moderation (Pending review)
#add_feedback "fb-003" "res-103" "loc-002" "Jane" "Smith" "SERVICE_QUALITY" "1" "The waiter was so slow and impolite!" false false
#
## 7. Anonymous glowing review for food
#add_feedback "fb-004" "res-104" "loc-002" "" "" "CUISINE_EXPERIENCE" "5" "Best lava cake I have ever had!" true true
#
## 8. Anonymous feedback, perfect service
#add_feedback "fb-008" "res-108" "loc-002" "" "" "SERVICE_QUALITY" "5" "The host was incredibly welcoming and sweet." true true
#
## 9. Verified user, terrible food experience
#add_feedback "fb-009" "res-109" "loc-002" "David" "Wilson" "CUISINE_EXPERIENCE" "1" "Pasta was salty and cold. Very disappointed." false true
#
## 10. Verified user, good service, pending moderation
#add_feedback "fb-010" "res-110" "loc-002" "Sarah" "Taylor" "SERVICE_QUALITY" "4" "Nice place, very clean tables and fast service." false false