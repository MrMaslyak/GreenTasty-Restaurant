#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Locations"

echo "Adding locations to $TABLE_NAME..."

add_location() {
    local LOCATION_ID=$1
    local ADDRESS=$2
    local DESCRIPTION=$3
    local TOTAL_CAPACITY=$4
    local AVERAGE_OCCUPANCY=$5
    local IMAGE_URL=$6
    local RATING=$7

    echo "  -> Adding $LOCATION_ID ($ADDRESS)..."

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

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $LOCATION_ID"
}

# ==========================================
# Locations
# ==========================================

add_location "loc-001" "48 Rustaveli Avenue" \
  "Located on bustling Rustaveli Avenue, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "10" "90" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_1.jpg" "4.73"

add_location "loc-002" "14 Baratashvili Street" \
  "Located on bustling Baratashvili Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "16" "78" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_2.jpg" "4.73"

add_location "loc-003" "9 Abashidze Street" \
  "Located on bustling Abashidze Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "20" "99" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_3.jpg" "4.73"

add_location "loc-004" "5 Chavchavadze Avenue" \
  "Located on bustling Chavchavadze Avenue, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "12" "85" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_4.jpg" "4.73"

echo "Done! Total: 4 locations added."