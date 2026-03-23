#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Configuration
REGION="eu-north-1"
POOL_NAME="tm5-user-pool"
TABLE_NAME="test-Users"

echo "Registering users..."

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
        --table-name "$TABLE_NAME" \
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
    local GROUP=$6  # CUSTOMER, WAITER, or ADMIN

    echo "  -> Registering $EMAIL..."

    # Create user directly in Cognito
    aws cognito-idp admin-create-user \
        --user-pool-id "$POOL_ID" \
        --username "$EMAIL" \
        --user-attributes \
            Name=email,Value="$EMAIL" \
            Name=given_name,Value="$FIRST_NAME" \
            Name=family_name,Value="$LAST_NAME" \
            Name=email_verified,Value=true \
        --message-action SUPPRESS \
        --region "$REGION" > /dev/null 2>&1

    # Set permanent password
    aws cognito-idp admin-set-user-password \
        --user-pool-id "$POOL_ID" \
        --username "$EMAIL" \
        --password "$PASSWORD" \
        --permanent \
        --region "$REGION" > /dev/null 2>&1

    # Add to Cognito group
    aws cognito-idp admin-add-user-to-group \
        --user-pool-id "$POOL_ID" \
        --username "$EMAIL" \
        --group-name "$GROUP" \
        --region "$REGION" > /dev/null 2>&1

    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    local SEARCH_STRING=$(echo "$FIRST_NAME $LAST_NAME $EMAIL" | tr '[:upper:]' '[:lower:]')

    # Save user directly to DynamoDB
    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{
            \"userId\": {\"S\": \"$EMAIL\"},
            \"email\": {\"S\": \"$EMAIL\"},
            \"firstName\": {\"S\": \"$FIRST_NAME\"},
            \"lastName\": {\"S\": \"$LAST_NAME\"},
            \"searchString\": {\"S\": \"$SEARCH_STRING\"},
            \"role\": {\"S\": \"$GROUP\"},
            \"avatarUrl\": {\"S\": \"$AVATAR_URL\"},
            \"createdAt\": {\"S\": \"$CREATED_AT\"},
            \"updatedAt\": {\"S\": \"$CREATED_AT\"}
        }" \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed for $EMAIL"
    fi
}

# ==========================================
# Execute Test Registrations
# Format: register_user <firstName> <lastName> <email> <password> <avatarUrl>
# ==========================================

register_user "John"     "Smith"   "john@example.com"      "Test123!" "customers/customer_1.png" "CUSTOMER"
register_user "John"     "Smith"   "waiter@example.com"    "Test123!" "staff/waiter_1.jpg" "WAITER"
register_user "John"     "Smith"   "admin@example.com"     "Test123!" "staff/waiter_1.jpg" "ADMIN"