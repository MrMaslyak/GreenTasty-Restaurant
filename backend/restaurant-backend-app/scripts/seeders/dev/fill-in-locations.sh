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
  "10" "90" "locations/location_1.jpg" "4.73"

add_location "loc-002" "14 Baratashvili Street" \
  "Located on bustling Baratashvili Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "16" "78" "locations/location_2.jpg" "4.73"

add_location "loc-003" "9 Abashidze Street" \
  "Located on bustling Abashidze Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." \
  "20" "99" "locations/location_3.jpg" "4.73"

add_location "loc-004" "22 Chavchavadze Avenue" \
  "Nestled in the vibrant Vake district on Chavchavadze Avenue, this branch is a favourite among students and young professionals. The interior blends industrial design with warm wooden accents, creating a welcoming space for any occasion. Our chefs craft seasonal menus inspired by both traditional Georgian recipes and contemporary European cuisine. Perfect for weekend brunches, business lunches, or evening gatherings with friends." \
  "14" "85" "locations/location_1.jpg" "4.61"

add_location "loc-005" "7 Kostava Street" \
  "Situated near the heart of Tbilisi on Kostava Street, this location combines modern minimalist design with the warmth of Georgian hospitality. A favourite spot for both locals and tourists, we serve a carefully curated menu of seasonal dishes made from organic, farm-fresh ingredients. The cozy interior and friendly staff make every visit a memorable experience, whether for a quick coffee or a full dining experience." \
  "12" "74" "locations/location_2.jpg" "4.55"

add_location "loc-006" "33 Pekini Avenue" \
  "Our Pekini Avenue branch brings a relaxed neighbourhood vibe to the busy city landscape. With a focus on comfort food elevated by fresh, quality ingredients, this location is beloved by families and regular diners alike. The menu features Georgian classics alongside international favourites, with a dedicated kids menu and weekend brunch specials. The leafy outdoor seating area makes it a perfect escape from the city bustle." \
  "18" "81" "locations/location_3.jpg" "4.68"

echo "Done! Total: 6 locations added."