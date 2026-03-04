#!/bin/bash

echo "Starting Main Project Database Population..."

# ==========================================
# 1. Handle AWS Authentication
# ==========================================
CURRENT_IDENTITY=$(aws sts get-caller-identity --query 'Arn' --output text 2>/dev/null)

if [[ "$CURRENT_IDENTITY" == *"DeveloperAccessRoleTeam5"* ]]; then
    echo "  -> Already running as DeveloperAccessRoleTeam5."
else
    echo "  -> Base identity detected. Assuming DeveloperAccessRoleTeam5..."

    CREDENTIALS=$(aws sts assume-role \
      --role-arn arn:aws:iam::864899830479:role/org/DeveloperAccessRoleTeam5 \
      --role-session-name db-population-session \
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

# Export the region so the AWS CLI in child scripts knows exactly where to go
export AWS_DEFAULT_REGION="eu-north-1"

# ==========================================
# 2. Execute Child Scripts
# ==========================================

echo "--- Populating Staff Email List ---"
if [ -x "./seeders/fill-in-staff-email-list.sh" ]; then
    ./seeders/fill-in-staff-email-list.sh
else
    echo "  ! Error: fill-in-staff-email-list.sh not found or not executable."
fi

echo "--- Populating Locations ---"
if [ -x "./seeders/fill-in-locations.sh" ]; then
    ./seeders/fill-in-locations.sh
else
    echo "  ! Error: ./fill-in-locations.sh not found or not executable."
fi

echo "--- Populating Dishes ---"
if [ -x "./seeders/fill-in-menu.sh" ]; then
    ./seeders/fill-in-menu.sh
else
    echo "  ! Error: ./fill-in-menu.sh not found or not executable."
fi

echo "--- Populating Tables ---"
if [ -x "./seeders/fill-in-tables.sh" ]; then
    ./seeders/fill-in-tables.sh
else
    echo "  ! Error: ./fill-in-tables.sh not found or not executable."
fi

echo "--- Populating Feedbacks ---"
if [ -x "./seeders/fill-in-feedbacks.sh" ]; then
    ./seeders/fill-in-feedbacks.sh
else
    echo "  ! Error: ./fill-in-feedbacks.sh not found or not executable."
fi

echo "--- Populating Reservations ---"
if [ -x "./seeders/fill-in-reservations.sh" ]; then
    ./seeders/fill-in-reservations.sh
else
    echo "  ! Error: ./fill-in-reservations.sh not found or not executable."
fi

echo "--- Populating Orders ---"
if [ -x "./seeders/fill-in-orders.sh" ]; then
    ./seeders/fill-in-orders.sh
else
    echo "  ! Error: ./fill-in-orders.sh not found or not executable."
fi

echo "--- Registering Users ---"
if [ -x "./seeders/register-users.sh" ]; then
    ./seeders/register-users.sh
else
    echo "  ! Error: ./register-users.sh not found or not executable."
fi

echo "Database population complete!"