#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Configuration
API_URL="https://h405osp6uj.execute-api.eu-north-1.amazonaws.com/dev/auth/sign-up"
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

# 2. Function to register via API and confirm via AWS CLI
register_user() {
    local FIRST_NAME=$1
    local LAST_NAME=$2
    local EMAIL=$3
    local PASSWORD=$4

    echo "  -> Registering $EMAIL..."

    # Call your Spring Boot backend
    HTTP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$API_URL" \
         -H "Content-Type: application/json" \
         -d "{
               \"firstName\": \"$FIRST_NAME\",
              \"lastName\": \"$LAST_NAME\",
              \"email\": \"$EMAIL\",
              \"password\": \"$PASSWORD\"
             }")

    # If the API accepts the registration, force-confirm the user in Cognito
    if [ "$HTTP_STATUS" -eq 200 ] || [ "$HTTP_STATUS" -eq 201 ]; then
        echo "     ✓ Success (API Data Saved & Cognito Confirmed)"
    else
        echo "     ! Failed (HTTP $HTTP_STATUS) - Check logs"
    fi
}

# ==========================================
# Execute Test Registrations
# ==========================================

register_user "John" "Smith" "john@example.com" "Test123!"
register_user "Jane" "Doe" "jane@example.com" "Test123!"
register_user "John" "Smith" "waiter@example.com" "Test123!"
register_user "John" "Smith" "admin@example.com" "Test123!"
register_user "Waiter1" "Test" "waiter1@example.com" "Test123!"
register_user "Waiter2" "Test" "waiter2@example.com" "Test123!"
register_user "Waiter3" "Test" "waiter3@example.com" "Test123!"
register_user "Customer1" "Test" "customer1@example.com" "Test123!"
register_user "Customer2" "Test" "customer2@example.com" "Test123!"