#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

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
    local AVATAR_URL=${11}

    local CREATED_AT=$(date -u +"%Y-%m-%dT%H:%M:%SZ")

    echo "  -> $FEEDBACK_ID | $LOCATION_ID | $TYPE | rating=$RATING..."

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

    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$FIRST_NAME" ] && [ -n "$LAST_NAME" ]; then
        ITEM_JSON="$ITEM_JSON, \"firstName\": {\"S\": \"$FIRST_NAME\"}, \"lastName\": {\"S\": \"$LAST_NAME\"}"

        if [ -n "$AVATAR_URL" ]; then
            ITEM_JSON="$ITEM_JSON, \"avatarUrl\": {\"S\": \"$AVATAR_URL\"}"
        fi
    fi

    if [ -n "$COMMENT" ]; then
        ITEM_JSON="$ITEM_JSON, \"comment\": {\"S\": \"$COMMENT\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $FEEDBACK_ID"
}

# Format: add_feedback <feedbackId> <reservationId> <locationId> <firstName> <lastName> <type> <rating> <comment> <isAnonymous> <isModerated> <avatarUrl>

echo "--- Location 1: 48 Rustaveli Avenue ---"
add_feedback "fb-101" "res-101" "loc-001" "Alice" "Johnson" "SERVICE_QUALITY" "5" "The waiter was fantastic and very attentive!" false true "customers/customer_1.png"
add_feedback "fb-102" "res-102" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "3" ""                                                        true  true  "customers/customer_1.png"
add_feedback "fb-103" "res-103" "loc-001" "Bob"     "Smith"    "CUISINE_EXPERIENCE" "4" "The steak was good but slightly undercooked."            false true "customers/customer_1.png"
add_feedback "fb-104" "res-104" "loc-001" ""        ""         "SERVICE_QUALITY"    "2" "Waited 30 minutes just to get the menu."                 true  true "customers/customer_1.png"
add_feedback "fb-105" "res-105" "loc-001" "Carol"   "Williams" "CUISINE_EXPERIENCE" "5" "Absolutely flawless dishes. The chef is amazing!"        false true "customers/customer_1.png"
add_feedback "fb-106" "res-106" "loc-001" "David"   "Brown"    "SERVICE_QUALITY"    "4" "Friendly staff and cozy atmosphere."                     false true "customers/customer_1.png"
add_feedback "fb-107" "res-107" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "5" "Best meal I have had in Tbilisi!"                        true  true "customers/customer_1.png"
add_feedback "fb-108" "res-101" "loc-001" "Emma"    "Jones"    "SERVICE_QUALITY"    "1" "Incredibly rude waiter, will not come back."             false false "customers/customer_1.png"

echo "--- Location 2: 14 Baratashvili Street ---"
add_feedback "fb-201" "res-201" "loc-002" "Frank"   "Garcia"   "SERVICE_QUALITY"    "1" "The waiter was slow and impolite!"                       false false "customers/customer_2.png"
add_feedback "fb-202" "res-202" "loc-002" ""        ""         "CUISINE_EXPERIENCE" "5" "Best lava cake I have ever had!"                         true  true "customers/customer_2.png"
add_feedback "fb-203" "res-203" "loc-002" ""        ""         "SERVICE_QUALITY"    "5" "The host was incredibly welcoming and sweet."             true  true "customers/customer_2.png"
add_feedback "fb-204" "res-204" "loc-002" "Grace"   "Martinez" "CUISINE_EXPERIENCE" "1" "Pasta was salty and cold. Very disappointed."            false true "customers/customer_2.png"
add_feedback "fb-205" "res-205" "loc-002" "Henry"   "Davis"    "SERVICE_QUALITY"    "4" "Nice place, very clean tables and fast service."         false false "customers/customer_2.png"
add_feedback "fb-206" "res-206" "loc-002" ""        ""         "CUISINE_EXPERIENCE" "4" "Great variety on the menu, fresh ingredients."           true  true "customers/customer_2.png"
add_feedback "fb-207" "res-207" "loc-002" "Isabelle""Wilson"   "SERVICE_QUALITY"    "5" "Exceptional service from start to finish."               false true "customers/customer_2.png"
add_feedback "fb-208" "res-201" "loc-002" "James"   "Taylor"   "CUISINE_EXPERIENCE" "3" "Food was decent but nothing extraordinary."              false true "customers/customer_2.png"

echo "--- Location 3: 9 Abashidze Street ---"
add_feedback "fb-301" "res-301" "loc-003" "Kate"    "Anderson" "CUISINE_EXPERIENCE" "5" "The mtsvadi was perfectly seasoned, outstanding!"        false true "customers/customer_3.png"
add_feedback "fb-302" "res-302" "loc-003" ""        ""         "SERVICE_QUALITY"    "4" "Quick and professional service."                         true  true "customers/customer_3.png"
add_feedback "fb-303" "res-303" "loc-003" "Liam"    "Thomas"   "CUISINE_EXPERIENCE" "2" "The soup was lukewarm and lacked flavour."               false true "customers/customer_3.png"
add_feedback "fb-304" "res-304" "loc-003" ""        ""         "SERVICE_QUALITY"    "5" "Waiter remembered my allergy without me reminding him."  true  true "customers/customer_3.png"
add_feedback "fb-305" "res-305" "loc-003" "Mia"     "Jackson"  "CUISINE_EXPERIENCE" "4" "Lovely Georgian fusion dishes, will return."             false true "customers/customer_3.png"
add_feedback "fb-306" "res-306" "loc-003" "Noah"    "White"    "SERVICE_QUALITY"    "3" "Service was okay, nothing special."                      false true "customers/customer_3.png"
add_feedback "fb-307" "res-307" "loc-003" ""        ""         "CUISINE_EXPERIENCE" "5" "Every dish was a masterpiece. Highly recommend!"         true  true "customers/customer_3.png"
add_feedback "fb-308" "res-301" "loc-003" "Olivia"  "Harris"   "SERVICE_QUALITY"    "1" "Order was wrong twice and no apology given."             false false "customers/customer_3.png"

echo "--- Location 4: 22 Chavchavadze Avenue ---"
add_feedback "fb-401" "res-401" "loc-004" "Paul"    "Martin"   "CUISINE_EXPERIENCE" "5" "Duck breast was cooked to perfection!"                   false true "customers/customer_1.png"
add_feedback "fb-402" "res-402" "loc-004" ""        ""         "SERVICE_QUALITY"    "4" "Attentive staff and beautiful interior."                  true  true "customers/customer_1.png"
add_feedback "fb-403" "res-403" "loc-004" "Quinn"   "Thompson" "CUISINE_EXPERIENCE" "3" "Good food but portion sizes were too small."             false true "customers/customer_1.png"
add_feedback "fb-404" "res-404" "loc-004" "Rachel"  "Moore"    "SERVICE_QUALITY"    "5" "The manager personally checked on us. Wonderful!"        false true "customers/customer_1.png"
add_feedback "fb-405" "res-405" "loc-004" ""        ""         "CUISINE_EXPERIENCE" "4" "Fresh ingredients, creative presentation."                true  true "customers/customer_1.png"
add_feedback "fb-406" "res-406" "loc-004" "Sam"     "Lee"      "SERVICE_QUALITY"    "2" "Had to ask three times for the bill."                    false false "customers/customer_1.png"
add_feedback "fb-407" "res-401" "loc-004" ""        ""         "CUISINE_EXPERIENCE" "5" "Truffle pasta was divine, best in the city."             true  true "customers/customer_1.png"

echo "--- Location 5: 7 Kostava Street ---"
add_feedback "fb-501" "res-501" "loc-005" "Tina"    "Clark"    "CUISINE_EXPERIENCE" "5" "Avocado toast was fresh and beautifully presented."      false true "customers/customer_2.png"
add_feedback "fb-502" "res-502" "loc-005" ""        ""         "SERVICE_QUALITY"    "4" "Smooth and pleasant dining experience."                   true  true "customers/customer_2.png"
add_feedback "fb-503" "res-503" "loc-005" "Uma"     "Lewis"    "CUISINE_EXPERIENCE" "2" "Fish and chips were greasy and overpriced."              false true "customers/customer_2.png"
add_feedback "fb-504" "res-504" "loc-005" "Alice"   "Johnson"  "SERVICE_QUALITY"    "5" "Staff went above and beyond for my birthday dinner."     false true "customers/customer_2.png"
add_feedback "fb-505" "res-505" "loc-005" ""        ""         "CUISINE_EXPERIENCE" "4" "Great coffee and pastries in the morning."                true  true "customers/customer_2.png"
add_feedback "fb-506" "res-501" "loc-005" "Bob"     "Smith"    "SERVICE_QUALITY"    "3" "Average service, took long to take our order."           false true "customers/customer_2.png"

echo "--- Location 6: 33 Pekini Avenue ---"
add_feedback "fb-601" "res-601" "loc-006" "Carol"   "Williams" "CUISINE_EXPERIENCE" "5" "Khinkali were juicy and full of flavour, authentic!"     false true "customers/customer_3.png"
add_feedback "fb-602" "res-602" "loc-006" ""        ""         "SERVICE_QUALITY"    "5" "Warm Georgian hospitality at its finest."                 true  true "customers/customer_3.png"
add_feedback "fb-603" "res-603" "loc-006" "David"   "Brown"    "CUISINE_EXPERIENCE" "4" "Chakapuli was seasonal and tasted homemade."             false true "customers/customer_3.png"
add_feedback "fb-604" "res-604" "loc-006" "Emma"    "Jones"    "SERVICE_QUALITY"    "3" "Decent service but the wait was longer than expected."   false true "customers/customer_3.png"
add_feedback "fb-605" "res-605" "loc-006" ""        ""         "CUISINE_EXPERIENCE" "5" "Rose and pistachio tart was an incredible dessert!"      true  true "customers/customer_3.png"
add_feedback "fb-606" "res-606" "loc-006" "Frank"   "Garcia"   "SERVICE_QUALITY"    "4" "Staff were friendly and accommodating with our group."   false true "customers/customer_3.png"
add_feedback "fb-607" "res-601" "loc-006" ""        ""         "CUISINE_EXPERIENCE" "1" "Lobiani was dry and served cold. Very disappointing."    true  false "customers/customer_3.png"

echo "Done! Total: 47 feedbacks added."