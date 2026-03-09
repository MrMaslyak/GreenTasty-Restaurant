#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Ensure this exactly matches the table name deployed by Syndicate
TABLE_NAME="dev-Locations"

echo "Adding locations to $TABLE_NAME..."

# Updated function to accept all required fields
add_location() {
    local LOCATION_ID=$1
    local ADDRESS=$2
    local DESCRIPTION=$3
    local TOTAL_CAPACITY=$4
    local AVERAGE_OCCUPANCY=$5
    local IMAGE_URL=$6
    local RATING=$7

    echo "  -> Adding $LOCATION_ID..."

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{
            \"locationId\": {\"S\": \"$LOCATION_ID\"},
            \"address\": {\"S\": \"$ADDRESS\"},
            \"description\": {\"S\": \"$DESCRIPTION\"},
            \"totalCapacity\": {\"N\": \"$TOTAL_CAPACITY\"},
            \"averageOccupancy\": {\"N\": \"$AVERAGE_OCCUPANCY\"},
            \"imageUrl\": {\"S\": \"$IMAGE_URL\"},
            \"rating\": {\"N\": \"$RATING\"}
        }" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $LOCATION_ID"
    fi
}

# ==========================================
# Populate data exactly as defined in the Java List
# ==========================================

# Format: add_staff_member <email> <role> <locationId> <addedBy>
add_location "loc-001" "48 Rustaveli Avenue" "Located on bustling Rustaveli Avenue, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "10" "90" "locations/location_1.jpg" "4.73"
add_location "loc-002" "14 Baratashvili Street" "Located on bustling Baratashvili Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "16" "78" "locations/location_2.jpg" "4.73"
add_location "loc-003" "9 Abashidze Street" "Located on bustling Abashidze Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "20" "99" "locations/location_3.jpg" "4.73"

# Add any additional test cases below...