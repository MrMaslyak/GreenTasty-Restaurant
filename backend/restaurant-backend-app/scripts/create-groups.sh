#!/bin/bash

echo "Checking current AWS identity..."
CURRENT_IDENTITY=$(aws sts get-caller-identity --query 'Arn' --output text 2>/dev/null)

# Check if we are ALREADY the Developer role to prevent the "Inception" error
if [[ "$CURRENT_IDENTITY" == *"DeveloperAccessRoleTeam5"* ]]; then
    echo "  -> Already running as DeveloperAccessRoleTeam5. Skipping assume-role."
else
    echo "  -> Base identity detected. Assuming DeveloperAccessRoleTeam5..."

    CREDENTIALS=$(aws sts assume-role \
      --role-arn arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5 \
      --role-session-name bash-script-session \
      --query 'Credentials.[AccessKeyId,SecretAccessKey,SessionToken]' \
      --output text 2>/dev/null)

    if [ $? -ne 0 ]; then
        echo "Error: Failed to assume role. Your base AWS credentials have likely expired."
        echo "Please paste your fresh 'export' commands from the AWS portal and run again."
        exit 1
    fi

    export AWS_ACCESS_KEY_ID=$(echo $CREDENTIALS | awk '{print $1}')
    export AWS_SECRET_ACCESS_KEY=$(echo $CREDENTIALS | awk '{print $2}')
    export AWS_SESSION_TOKEN=$(echo $CREDENTIALS | awk '{print $3}')
    echo "  -> Role assumed successfully!"
fi

# ==========================================
# MAIN PROJECT CONFIGURATION
# ==========================================
REGION="eu-north-1"
POOL_NAME="tm5-user-pool"

echo "Fetching User Pool ID for '$POOL_NAME'..."

POOL_ID=$(aws cognito-idp list-user-pools \
    --max-results 60 \
    --region "$REGION" \
    --query "UserPools[?Name=='$POOL_NAME'].Id" \
    --output text)

if [ -z "$POOL_ID" ] || [ "$POOL_ID" == "None" ]; then
    echo "Error: Could not find User Pool named '$POOL_NAME'."
    exit 1
fi

echo "Found User Pool ID: $POOL_ID"
echo "Creating groups..."

create_group() {
    local GROUP_NAME=$1
    local DESCRIPTION=$2
    local PRECEDENCE=$3

    echo "Creating group: $GROUP_NAME..."

    aws cognito-idp create-group \
        --user-pool-id "$POOL_ID" \
        --group-name "$GROUP_NAME" \
        --description "$DESCRIPTION" \
        --precedence $PRECEDENCE \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "  ✓ Group '$GROUP_NAME' created successfully."
    else
        echo "  ! Failed to create '$GROUP_NAME' (it might already exist)."
    fi
}

# Create the standard restaurant roles
create_group "admin" "Group of people who have full access to the app." 1
create_group "waiter" "Group of people who provide service in the restaurant and manage reservations." 2
create_group "customer" "Group of people who can make orders, search the menu, choose a restaurant, make a reservation, give a feedback." 3

echo "Group configuration complete!"