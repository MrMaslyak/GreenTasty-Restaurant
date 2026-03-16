#!/bin/bash

# This script is meant to be SOURCED by other scripts, not run directly.

CURRENT_IDENTITY=$(aws sts get-caller-identity --query 'Arn' --output text 2>/dev/null)

if [[ "$CURRENT_IDENTITY" == *"DeveloperAccessRoleTeam5"* ]]; then
    echo "✅ Authentication: Already running as DeveloperAccessRoleTeam5."
else
    echo "🔄 Authentication: Assuming DeveloperAccessRoleTeam5..."

    CREDENTIALS=$(aws sts assume-role \
      --role-arn arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5 \
      --role-session-name seeder-auto-session \
      --query 'Credentials.[AccessKeyId,SecretAccessKey,SessionToken]' \
      --output text 2>/dev/null)

    if [ $? -ne 0 ]; then
        echo "❌ Error: Failed to assume role. Check your base AWS login."
        # Use return instead of exit so it doesn't kill the parent terminal if sourced manually
        return 1 2>/dev/null || exit 1
    fi

    export AWS_ACCESS_KEY_ID=$(echo $CREDENTIALS | awk '{print $1}')
    export AWS_SECRET_ACCESS_KEY=$(echo $CREDENTIALS | awk '{print $2}')
    export AWS_SESSION_TOKEN=$(echo $CREDENTIALS | awk '{print $3}')
    echo "✅ Authentication: Role assumed successfully!"
fi

export AWS_DEFAULT_REGION="eu-north-1"
echo "----------------------------------------"