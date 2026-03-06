#!/bin/bash

# 1. Dynamically find and source the auth helper script
source "$(dirname "$0")/../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting user deletion due to authentication failure."
    exit 1
fi

# Configuration
REGION="eu-north-1"
POOL_NAME="tm5-user-pool"
TABLE_NAME="dev-Users"

echo "Deleting users from DynamoDB and Cognito..."

# 1. Fetch User Pool ID dynamically
POOL_ID=$(aws cognito-idp list-user-pools \
    --max-results 60 \
    --region "$REGION" \
    --query "UserPools[?Name=='$POOL_NAME'].Id" \
    --output text)

if [ -z "$POOL_ID" ] || [ "$POOL_ID" == "None" ]; then
    echo "  ! Error: Could not find User Pool named '$POOL_NAME'."
    exit 1
fi

echo "  Found User Pool: $POOL_ID"

# 2. Function to delete user from DynamoDB
delete_from_dynamodb() {
    local EMAIL=$1

    aws dynamodb delete-item \
        --table-name "$TABLE_NAME" \
        --key "{\"userId\": {\"S\": \"$EMAIL\"}}" \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Removed from DynamoDB"
    else
        echo "     ! Failed to remove from DynamoDB (may not exist)"
    fi
}

# 3. Function to delete user from Cognito by email
delete_from_cognito() {
    local EMAIL=$1

    # Find the Cognito username (UUID) by email
    COGNITO_USERNAME=$(aws cognito-idp list-users \
        --user-pool-id "$POOL_ID" \
        --filter "email = \"$EMAIL\"" \
        --region "$REGION" \
        --query "Users[0].Username" \
        --output text 2>/dev/null)

    if [ -z "$COGNITO_USERNAME" ] || [ "$COGNITO_USERNAME" == "None" ]; then
        echo "     ! User not found in Cognito (may already be deleted)"
        return
    fi

    aws cognito-idp admin-delete-user \
        --user-pool-id "$POOL_ID" \
        --username "$COGNITO_USERNAME" \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Removed from Cognito"
    else
        echo "     ! Failed to remove from Cognito"
    fi
}

# 4. Main delete function
delete_user() {
    local EMAIL=$1

    echo "  -> Deleting $EMAIL..."
    delete_from_cognito "$EMAIL"
    delete_from_dynamodb "$EMAIL"
    echo "     Done"
}

# ==========================================
# Execute Deletions
# Format: delete_user <email>
# ==========================================

delete_user "john@example.com"
delete_user "jane@example.com"
delete_user "waiter@example.com"
delete_user "admin@example.com"
delete_user "waiter1@example.com"
delete_user "waiter2@example.com"
delete_user "waiter3@example.com"
delete_user "customer1@example.com"
delete_user "customer2@example.com"

echo ""
echo "✓ Deletion complete."