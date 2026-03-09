#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-MenuItems"

echo "Adding menu items to $TABLE_NAME..."

add_menu_item() {
    local DISH_ID=$1
    local NAME=$2
    local CATEGORY=$3
    local PRICE=$4
    local WEIGHT=$5
    local IS_AVAILABLE=$6
    local INGREDIENTS=$7
    local ORDER_COUNT=$8
    local DISH_URL=$9

    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding $NAME ($CATEGORY)..."

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{
            \"dishId\": {\"S\": \"$DISH_ID\"},
            \"name\": {\"S\": \"$NAME\"},
            \"category\": {\"S\": \"$CATEGORY\"},
            \"price\": {\"N\": \"$PRICE\"},
            \"weight\": {\"N\": \"$WEIGHT\"},
            \"isAvailable\": {\"BOOL\": $IS_AVAILABLE},
            \"createdAt\": {\"S\": \"$CREATED_AT\"},
            \"ingredients\": {\"L\": [$INGREDIENTS]},
            \"orderCount\": {\"N\": \"$ORDER_COUNT\"},
            \"dishUrl\": {\"S\": \"$DISH_URL\"}
        }" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $DISH_ID"
    fi
}

# Format: add_menu_item <dishId> <name> <category> <price> <weight> <isAvailable> <ingredients> <orderCount> <dishUrl>

# Popular dishes (orderCount >= 10)
add_menu_item "dish-001" "Fresh Strawberry Mint Salad" "APPETIZER" "12" "430" true \
  '{"S": "strawberry"}, {"S": "mint"}, {"S": "olive oil"}, {"S": "lemon"}' "25" \
  "dishes/dish_1.png"

add_menu_item "dish-002" "Grilled Salmon" "MAIN_COURSE" "28" "430" true \
  '{"S": "salmon"}, {"S": "lemon"}, {"S": "herbs"}, {"S": "garlic butter"}' "42" \
  "dishes/dish_2.png"

add_menu_item "dish-003" "Chocolate Lava Cake" "DESSERT" "9" "430" false \
  '{"S": "chocolate"}, {"S": "butter"}, {"S": "eggs"}, {"S": "flour"}' "18" \
  "dishes/dish_3.png"

# Non-popular dishes (orderCount < 10)
add_menu_item "dish-004" "Caesar Salad" "APPETIZER" "11" "320" true \
  '{"S": "romaine"}, {"S": "parmesan"}, {"S": "croutons"}, {"S": "caesar dressing"}' "5" \
  "dishes/dish_4.png"

add_menu_item "dish-005" "Beef Steak" "MAIN_COURSE" "35" "500" true \
  '{"S": "beef"}, {"S": "salt"}, {"S": "pepper"}, {"S": "rosemary"}' "3" \
  "dishes/dish_5.png"

add_menu_item "dish-006" "Tiramisu" "DESSERT" "8" "200" true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' "7" \
  "dishes/dish_6.png"

add_menu_item "dish-007" "Bruschetta with Tomato & Basil" "APPETIZER" "10" "180" true \
  '{"S": "baguette"}, {"S": "tomato"}, {"S": "basil"}, {"S": "garlic"}, {"S": "olive oil"}' "31" \
  "dishes/dish_7.png"

add_menu_item "dish-008" "Crème Brûlée" "DESSERT" "8" "150" true \
  '{"S": "cream"}, {"S": "egg yolks"}, {"S": "sugar"}, {"S": "vanilla"}' "22" \
  "dishes/dish_8.png"

echo ""
echo "Done! Popular dishes (orderCount >= 10): dish-001, dish-002, dish-003"
echo "Non-popular dishes (orderCount < 10): dish-004, dish-005, dish-006"