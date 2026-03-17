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
DEV_TABLE_NAME="dev-Users"
TEST_TABLE_NAME="test-Users"

echo "=========================================="
echo "🧨 WIPE ALL USERS INITIATED"
echo "=========================================="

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
echo ""

# 2. Wipe Cognito Users
echo "--- Wiping Cognito Users ---"
# Get all usernames (UUIDs) from Cognito
COGNITO_USERNAMES=$(aws cognito-idp list-users \
    --user-pool-id "$POOL_ID" \
    --region "$REGION" \
    --query "Users[*].Username" \
    --output text)

if [ -z "$COGNITO_USERNAMES" ] || [ "$COGNITO_USERNAMES" == "None" ]; then
    echo "  Cognito is already empty."
else
    for USERNAME in $COGNITO_USERNAMES; do
        echo "  -> Deleting Cognito User: $USERNAME"
        aws cognito-idp admin-delete-user \
            --user-pool-id "$POOL_ID" \
            --username "$USERNAME" \
            --region "$REGION" > /dev/null 2>&1
    done
    echo "  ✓ Cognito wipe complete."
fi

echo ""

# 3. Wipe DynamoDB Users
echo "--- Wiping DynamoDB Users ($DEV_TABLE_NAME) ---"
# Scan the table to get all userIds
# Note: Assuming your Partition Key is exactly "userId" of type String (S)
DYNAMO_USER_IDS=$(aws dynamodb scan \
    --table-name "$DEV_TABLE_NAME" \
    --region "$REGION" \
    --query "Items[*].userId.S" \
    --output text)

if [ -z "$DYNAMO_USER_IDS" ] || [ "$DYNAMO_USER_IDS" == "None" ]; then
    echo "  DynamoDB table is already empty."
else
    for USER_ID in $DYNAMO_USER_IDS; do
        echo "  -> Deleting DynamoDB User: $USER_ID"
        aws dynamodb delete-item \
            --table-name "$DEV_TABLE_NAME" \
            --key "{\"userId\": {\"S\": \"$USER_ID\"}}" \
            --region "$REGION" > /dev/null 2>&1
    done
    echo "  ✓ DynamoDB wipe complete."
fi

# 4. Wipe DynamoDB Users
echo "--- Wiping DynamoDB Users ($TEST_TABLE_NAME) ---"
# Scan the table to get all userIds
# Note: Assuming your Partition Key is exactly "userId" of type String (S)
DYNAMO_USER_IDS=$(aws dynamodb scan \
    --table-name "$TEST_TABLE_NAME" \
    --region "$REGION" \
    --query "Items[*].userId.S" \
    --output text)

if [ -z "$DYNAMO_USER_IDS" ] || [ "$DYNAMO_USER_IDS" == "None" ]; then
    echo "  DynamoDB table is already empty."
else
    for USER_ID in $DYNAMO_USER_IDS; do
        echo "  -> Deleting DynamoDB User: $USER_ID"
        aws dynamodb delete-item \
            --table-name "$TEST_TABLE_NAME" \
            --key "{\"userId\": {\"S\": \"$USER_ID\"}}" \
            --region "$REGION" > /dev/null 2>&1
    done
    echo "  ✓ DynamoDB wipe complete."
fi

echo ""
echo "=========================================="
echo "✓ All users have been successfully purged."
echo "=========================================="