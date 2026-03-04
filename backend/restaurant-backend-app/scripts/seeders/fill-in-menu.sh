#!/bin/bash

TABLE_NAME="dev-MenuItems"

echo "Adding menu items to $TABLE_NAME..."

# Function to handle multiple DynamoDB data types
add_menu_item() {
    local DISH_ID=$1
    local NAME=$2
    local CATEGORY=$3
    local PRICE=$4
    local WEIGHT=$5
    local IS_AVAILABLE=$6
    local INGREDIENTS=$7 # Passed as a formatted DynamoDB List

    # Generate current UTC timestamp equivalent to Java's Instant.now().toString()
    local CREATED_AT=$(date -u +"%Y-%m-%dT%H:%M:%SZ")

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
            \"ingredients\": {\"L\": [$INGREDIENTS]}
        }" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $DISH_ID"
    fi
}

# ==========================================
# Populate data exactly as defined in the Java List
# ==========================================

# Format: add_menu_item <dishId> <name> <category> <price> <isAvailable> <ingredients_json_list>

add_menu_item "dish-001" "Fresh Strawberry Mint Salad" "APPETIZER" "12" "430" true '{"S": "strawberry"}, {"S": "mint"}, {"S": "olive oil"}, {"S": "lemon"}'

add_menu_item "dish-002" "Grilled Salmon" "MAIN_COURSE" "28" "430" true '{"S": "salmon"}, {"S": "lemon"}, {"S": "herbs"}, {"S": "garlic butter"}'

add_menu_item "dish-003" "Chocolate Lava Cake" "DESSERT" "9" "430" false '{"S": "chocolate"}, {"S": "butter"}, {"S": "eggs"}, {"S": "flour"}'