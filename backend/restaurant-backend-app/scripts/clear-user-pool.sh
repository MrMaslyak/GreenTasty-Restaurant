#!/bin/bash

source "$(dirname "$0")/auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting due to authentication failure."
    exit 1
fi

USER_POOL_ID="eu-north-1_tYjYX92Dt"

if [ -z "$USER_POOL_ID" ]; then
    echo "ERROR: COGNITO_USER_POOL_ID is not set"
    exit 1
fi

echo "Deleting all users from pool: $USER_POOL_ID"

PAGINATION_TOKEN=""
DELETED=0
FAILED=0

while true; do
    if [ -z "$PAGINATION_TOKEN" ]; then
        RESULT=$(aws cognito-idp list-users \
            --user-pool-id "$USER_POOL_ID" \
            --limit 60 \
            --output json)
    else
        RESULT=$(aws cognito-idp list-users \
            --user-pool-id "$USER_POOL_ID" \
            --limit 60 \
            --pagination-token "$PAGINATION_TOKEN" \
            --output json)
    fi

    USERNAMES=$(echo "$RESULT" | python3 -c "
import json, sys
data = json.load(sys.stdin)
for u in data.get('Users', []):
    print(u['Username'])
")

    if [ -z "$USERNAMES" ]; then
        echo "No more users found."
        break
    fi

    while IFS= read -r USERNAME; do
        echo "  -> Deleting: $USERNAME"
        aws cognito-idp admin-delete-user \
            --user-pool-id "$USER_POOL_ID" \
            --username "$USERNAME" > /dev/null 2>&1

        if [ $? -eq 0 ]; then
            echo "     ✓ Deleted"
            ((DELETED++))
        else
            echo "     ! Failed to delete $USERNAME"
            ((FAILED++))
        fi
    done <<< "$USERNAMES"

    PAGINATION_TOKEN=$(echo "$RESULT" | python3 -c "
import json, sys
data = json.load(sys.stdin)
print(data.get('PaginationToken', ''))
")

    if [ -z "$PAGINATION_TOKEN" ]; then
        break
    fi
done

echo ""
echo "✓ Done. Deleted: $DELETED | Failed: $FAILED"