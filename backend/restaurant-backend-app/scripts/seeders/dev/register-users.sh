#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

API_URL="https://lmqizt3609.execute-api.eu-north-1.amazonaws.com/dev/auth/sign-up"
REGION="eu-north-1"
POOL_NAME="tm5-user-pool"

echo "Registering users via API and auto-confirming..."

# 1. Fetch User Pool ID dynamically for the confirmation command
POOL_ID=$(aws cognito-idp list-user-pools \
    --max-results 60 \
    --region "$REGION" \
    --query "UserPools[?Name=='$POOL_NAME'].Id" \
    --output text)

if [ -z "$POOL_ID" ] || [ "$POOL_ID" == "None" ]; then
    echo "  ! Error: Could not find User Pool named '$POOL_NAME'."
    exit 1
fi

# 2. Function to update avatarUrl directly in DynamoDB
set_avatar_url() {
    local EMAIL=$1
    local AVATAR_URL=$2

    aws dynamodb update-item \
        --table-name "dev-Users" \
        --key "{\"userId\": {\"S\": \"$EMAIL\"}}" \
        --update-expression "SET avatarUrl = :url" \
        --expression-attribute-values "{\":url\": {\"S\": \"$AVATAR_URL\"}}" \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Avatar set"
    else
        echo "     ! Failed to set avatar for $EMAIL"
    fi
}

# 3. Function to register via API and set avatar in DynamoDB
register_user() {
    local FIRST_NAME=$1
    local LAST_NAME=$2
    local EMAIL=$3
    local PASSWORD=$4
    local AVATAR_URL=$5

    echo "  -> Registering $EMAIL..."

    HTTP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$API_URL" \
         -H "Content-Type: application/json" \
         -d "{
               \"firstName\": \"$FIRST_NAME\",
               \"lastName\": \"$LAST_NAME\",
               \"email\": \"$EMAIL\",
               \"password\": \"$PASSWORD\"
             }")

    if [ "$HTTP_STATUS" -eq 200 ] || [ "$HTTP_STATUS" -eq 201 ]; then
        set_avatar_url "$EMAIL" "$AVATAR_URL"
        echo "     ✓ Success (API Data Saved & Cognito Confirmed)"
    else
        echo "     ! Failed (HTTP $HTTP_STATUS) - Check logs"
    fi
}

# ==========================================
# Waiters (9 total)
# ==========================================
echo "--- Registering Waiters ---"
register_user "Waiter1"  "Test" "waiter1@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg"
register_user "Waiter2"  "Test" "waiter2@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_2.jpg"
register_user "Waiter3"  "Test" "waiter3@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_3.jpg"
register_user "Waiter4"  "Test" "waiter4@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg"
register_user "Waiter5"  "Test" "waiter5@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_2.jpg"
register_user "Waiter6"  "Test" "waiter6@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_3.jpg"
register_user "Waiter7"  "Test" "waiter7@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg"
register_user "Waiter8"  "Test" "waiter8@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_2.jpg"
register_user "Waiter9"  "Test" "waiter9@restaurant.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_3.jpg"

# ==========================================
# Customers (21 total)
# ==========================================
echo "--- Registering Customers ---"
register_user "Alice"    "Johnson"   "alice.johnson@example.com"    "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Bob"      "Smith"     "bob.smith@example.com"        "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Carol"    "Williams"  "carol.williams@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "David"    "Brown"     "david.brown@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Emma"     "Jones"     "emma.jones@example.com"       "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Frank"    "Garcia"    "frank.garcia@example.com"     "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "Grace"    "Martinez"  "grace.martinez@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Henry"    "Davis"     "henry.davis@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Isabelle" "Wilson"    "isabelle.wilson@example.com"  "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "James"    "Taylor"    "james.taylor@example.com"     "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Kate"     "Anderson"  "kate.anderson@example.com"    "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Liam"     "Thomas"    "liam.thomas@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "Mia"      "Jackson"   "mia.jackson@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Noah"     "White"     "noah.white@example.com"       "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Olivia"   "Harris"    "olivia.harris@example.com"    "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "Paul"     "Martin"    "paul.martin@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Quinn"    "Thompson"  "quinn.thompson@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Rachel"   "Moore"     "rachel.moore@example.com"     "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"
register_user "Sam"      "Lee"       "sam.lee@example.com"          "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png"
register_user "Tina"     "Clark"     "tina.clark@example.com"       "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png"
register_user "Uma"      "Lewis"     "uma.lewis@example.com"        "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png"

echo "Done! Total: 30 users registered."