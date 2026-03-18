#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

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
    local IS_SPECIAL=${10}
    local LOCATION_ID=${11}

    local CREATED_AT=$(python3 -c "from datetime import datetime, timezone; print(datetime.now(timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ'))")

    echo "  -> Adding $NAME ($CATEGORY, special=$IS_SPECIAL)..."

    local ITEM_JSON="
        \"dishId\": {\"S\": \"$DISH_ID\"},
        \"itemType\": {\"S\": \"DISH\"},
        \"name\": {\"S\": \"$NAME\"},
        \"category\": {\"S\": \"$CATEGORY\"},
        \"price\": {\"N\": \"$PRICE\"},
        \"weight\": {\"N\": \"$WEIGHT\"},
        \"isAvailable\": {\"BOOL\": $IS_AVAILABLE},
        \"createdAt\": {\"S\": \"$CREATED_AT\"},
        \"ingredients\": {\"L\": [$INGREDIENTS]},
        \"orderCount\": {\"N\": \"$ORDER_COUNT\"},
        \"dishUrl\": {\"S\": \"$DISH_URL\"},
        \"isSpecial\": {\"BOOL\": $IS_SPECIAL}
    "

    if [ -n "$LOCATION_ID" ]; then
        ITEM_JSON="$ITEM_JSON, \"locationId\": {\"S\": \"$LOCATION_ID\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $DISH_ID"
}

# Format: add_menu_item <dishId> <name> <category> <price> <weight> <isAvailable> <ingredients> <orderCount> <dishUrl> <isSpecial> <locationId>

echo "--- Popular Regular Dishes (orderCount >= 10, isSpecial=false) ---"
add_menu_item "dish-001" "Fresh Strawberry Mint Salad" "APPETIZER"   "12" "430" true \
  '{"S": "strawberry"}, {"S": "mint"}, {"S": "olive oil"}, {"S": "lemon"}' \
  "25" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" false ""

add_menu_item "dish-002" "Grilled Salmon"              "MAIN_COURSE" "28" "430" true \
  '{"S": "salmon"}, {"S": "lemon"}, {"S": "herbs"}, {"S": "garlic butter"}' \
  "42" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" false ""

add_menu_item "dish-003" "Chocolate Lava Cake"         "DESSERT"     "9"  "430" false \
  '{"S": "chocolate"}, {"S": "butter"}, {"S": "eggs"}, {"S": "flour"}' \
  "18" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" false ""

add_menu_item "dish-007" "Bruschetta with Tomato & Basil" "APPETIZER" "10" "180" true \
  '{"S": "baguette"}, {"S": "tomato"}, {"S": "basil"}, {"S": "garlic"}, {"S": "olive oil"}' \
  "31" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" false ""

add_menu_item "dish-008" "Creme Brulee"                "DESSERT"     "8"  "150" true \
  '{"S": "cream"}, {"S": "egg yolks"}, {"S": "sugar"}, {"S": "vanilla"}' \
  "22" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" false ""

add_menu_item "dish-009" "Beef Tenderloin"             "MAIN_COURSE" "42" "450" true \
  '{"S": "beef tenderloin"}, {"S": "truffle butter"}, {"S": "thyme"}, {"S": "garlic"}' \
  "19" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" false ""

add_menu_item "dish-010" "Mushroom Risotto"            "MAIN_COURSE" "22" "380" true \
  '{"S": "arborio rice"}, {"S": "porcini mushrooms"}, {"S": "parmesan"}, {"S": "white wine"}' \
  "15" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" false ""

add_menu_item "dish-011" "Seafood Paella"              "MAIN_COURSE" "34" "520" true \
  '{"S": "rice"}, {"S": "shrimp"}, {"S": "mussels"}, {"S": "saffron"}, {"S": "bell pepper"}' \
  "13" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" false ""

add_menu_item "dish-012" "Tiramisu"                    "DESSERT"     "8"  "200" true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' \
  "11" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" false ""

echo "--- Non-Popular Regular Dishes (orderCount < 10, isSpecial=false) ---"
add_menu_item "dish-004" "Caesar Salad"    "APPETIZER"   "11" "320" true \
  '{"S": "romaine"}, {"S": "parmesan"}, {"S": "croutons"}, {"S": "caesar dressing"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" false ""

add_menu_item "dish-005" "Beef Steak"      "MAIN_COURSE" "35" "500" true \
  '{"S": "beef"}, {"S": "salt"}, {"S": "pepper"}, {"S": "rosemary"}' \
  "3" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" false ""

add_menu_item "dish-006" "Tiramisu Lite"   "DESSERT"     "8"  "200" true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" false ""

add_menu_item "dish-013" "Greek Salad"     "APPETIZER"   "10" "280" true \
  '{"S": "cucumber"}, {"S": "tomato"}, {"S": "feta"}, {"S": "olives"}, {"S": "oregano"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" false ""

add_menu_item "dish-014" "Chicken Wrap"    "MAIN_COURSE" "14" "300" true \
  '{"S": "chicken breast"}, {"S": "tortilla"}, {"S": "lettuce"}, {"S": "yogurt sauce"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" false ""

add_menu_item "dish-015" "Panna Cotta"     "DESSERT"     "7"  "160" true \
  '{"S": "cream"}, {"S": "gelatin"}, {"S": "vanilla"}, {"S": "berry coulis"}' \
  "2" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" false ""

echo "--- Speciality Dishes per Location (isSpecial=true) ---"
# loc-001: 48 Rustaveli Avenue & 22 Chavchavadze Avenue combined
add_menu_item "dish-sp-101" "Rustaveli Lamb Stew"        "MAIN_COURSE" "32" "480" true \
  '{"S": "lamb"}, {"S": "potato"}, {"S": "onion"}, {"S": "tomato"}, {"S": "Georgian spices"}' \
  "8" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" true "loc-001"

add_menu_item "dish-sp-102" "Churchkhela Parfait"        "DESSERT"     "11" "220" true \
  '{"S": "churchkhela"}, {"S": "cream"}, {"S": "walnut"}, {"S": "honey"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" true "loc-001"

add_menu_item "dish-sp-103" "Adjarian Khachapuri"        "APPETIZER"   "15" "400" true \
  '{"S": "dough"}, {"S": "sulguni cheese"}, {"S": "egg"}, {"S": "butter"}' \
  "9" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" true "loc-001"

add_menu_item "dish-sp-401" "Chavchavadze Duck Breast"   "MAIN_COURSE" "38" "420" true \
  '{"S": "duck breast"}, {"S": "cherry sauce"}, {"S": "thyme"}, {"S": "orange zest"}' \
  "9" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-001"

add_menu_item "dish-sp-402" "Smoked Salmon Tartare"      "APPETIZER"   "18" "200" true \
  '{"S": "smoked salmon"}, {"S": "capers"}, {"S": "red onion"}, {"S": "dill"}, {"S": "cream cheese"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-001"

add_menu_item "dish-sp-403" "Lavender Panna Cotta"       "DESSERT"     "9"  "160" true \
  '{"S": "cream"}, {"S": "lavender"}, {"S": "honey"}, {"S": "berry compote"}' \
  "3" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" true "loc-001"

# loc-002: 14 Baratashvili Street & 7 Kostava Street combined
add_menu_item "dish-sp-201" "Baratashvili Grilled Trout" "MAIN_COURSE" "29" "420" true \
  '{"S": "trout"}, {"S": "tarragon"}, {"S": "walnut sauce"}, {"S": "lemon"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" true "loc-002"

add_menu_item "dish-sp-202" "Pkhali Trio"                "APPETIZER"   "13" "250" true \
  '{"S": "spinach"}, {"S": "beetroot"}, {"S": "beans"}, {"S": "walnut"}, {"S": "garlic"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-002"

add_menu_item "dish-sp-203" "Honey-Walnut Baklava"       "DESSERT"     "9"  "180" true \
  '{"S": "phyllo dough"}, {"S": "walnut"}, {"S": "honey"}, {"S": "cinnamon"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-002"

add_menu_item "dish-sp-501" "Kostava Truffle Tagliatelle" "MAIN_COURSE" "33" "380" true \
  '{"S": "tagliatelle"}, {"S": "black truffle"}, {"S": "parmesan"}, {"S": "cream"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" true "loc-002"

add_menu_item "dish-sp-502" "Burrata & Heirloom Tomato"  "APPETIZER"   "16" "220" true \
  '{"S": "burrata"}, {"S": "heirloom tomato"}, {"S": "basil oil"}, {"S": "sea salt"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" true "loc-002"

add_menu_item "dish-sp-503" "Matcha Souffle"             "DESSERT"     "11" "170" true \
  '{"S": "matcha"}, {"S": "egg whites"}, {"S": "sugar"}, {"S": "cream"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" true "loc-002"

# loc-003: 9 Abashidze Street & 33 Pekini Avenue combined
add_menu_item "dish-sp-301" "Abashidze Mtsvadi"          "MAIN_COURSE" "36" "500" true \
  '{"S": "pork"}, {"S": "onion"}, {"S": "tkemali"}, {"S": "pomegranate"}' \
  "11" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" true "loc-003"

add_menu_item "dish-sp-302" "Lobiani Flatbread"          "APPETIZER"   "12" "300" true \
  '{"S": "dough"}, {"S": "kidney beans"}, {"S": "onion"}, {"S": "coriander"}' \
  "8" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" true "loc-003"

add_menu_item "dish-sp-303" "Gozinaki Cheesecake"        "DESSERT"     "10" "200" true \
  '{"S": "cream cheese"}, {"S": "gozinaki"}, {"S": "honey"}, {"S": "walnut"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" true "loc-003"

add_menu_item "dish-sp-601" "Pekini Slow-Roast Pork Ribs" "MAIN_COURSE" "40" "600" true \
  '{"S": "pork ribs"}, {"S": "BBQ sauce"}, {"S": "garlic"}, {"S": "smoked paprika"}' \
  "10" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-003"

add_menu_item "dish-sp-602" "Stuffed Vine Leaves"        "APPETIZER"   "14" "280" true \
  '{"S": "vine leaves"}, {"S": "rice"}, {"S": "minced meat"}, {"S": "herbs"}, {"S": "lemon"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-003"

add_menu_item "dish-sp-603" "Rose & Pistachio Tart"      "DESSERT"     "12" "190" true \
  '{"S": "pastry"}, {"S": "pistachio cream"}, {"S": "rose water"}, {"S": "raspberry"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" true "loc-003"

echo ""
echo "Done!"
echo "Popular dishes (orderCount >= 10): dish-001..003, 007..012"
echo "Non-popular dishes: dish-004..006, 013..015"
echo "Speciality dishes per location: dish-sp-101..603 (3 per location, 6 locations)"