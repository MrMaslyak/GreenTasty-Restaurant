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
    local CALORIES=$6
    local PROTEIN=$7
    local FATS=$8
    local CARBOHYDRATES=$9
    local VITAMINS_AND_MINERALS=${10}
    local IS_AVAILABLE=${11}
    local INGREDIENTS=${12}
    local ORDER_COUNT=${13}
    local DISH_URL=${14}
    local IS_SPECIAL=${15}
    local LOCATION_ID=${16}
    local IS_ON_STOP=${17}

    echo "  -> Adding $NAME ($CATEGORY, special=$IS_SPECIAL)..."

    local ITEM_JSON="
        \"dishId\": {\"S\": \"$DISH_ID\"},
        \"itemType\": {\"S\": \"DISH\"},
        \"name\": {\"S\": \"$NAME\"},
        \"category\": {\"S\": \"$CATEGORY\"},
        \"price\": {\"N\": \"$PRICE\"},
        \"weight\": {\"N\": \"$WEIGHT\"},
        \"calories\": {\"N\": \"$CALORIES\"},
        \"protein\": {\"S\": \"$PROTEIN\"},
        \"fats\": {\"S\": \"$FATS\"},
        \"carbohydrates\": {\"S\": \"$CARBOHYDRATES\"},
        \"vitaminsAndMinerals\": {\"L\": [$VITAMINS_AND_MINERALS]},
        \"isAvailable\": {\"BOOL\": $IS_AVAILABLE},
        \"ingredients\": {\"L\": [$INGREDIENTS]},
        \"orderCount\": {\"N\": \"$ORDER_COUNT\"},
        \"dishUrl\": {\"S\": \"$DISH_URL\"},
        \"isSpecial\": {\"BOOL\": $IS_SPECIAL},
        \"isOnStop\": {\"BOOL\": $IS_ON_STOP}
    "

    if [ -n "$LOCATION_ID" ]; then
        ITEM_JSON="$ITEM_JSON, \"locationId\": {\"S\": \"$LOCATION_ID\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $DISH_ID"
}

# Format: add_menu_item <dishId> <name> <category> <price> <weight> <calories> <protein> <fats> <carbohydrates>
# <vitaminsAndMinerals> <isAvailable> <ingredients> <orderCount> <dishUrl> <isSpecial> <locationId> <isOnStop>

echo "--- Popular Regular Dishes (orderCount >= 10, isSpecial=false) ---"
add_menu_item "dish-001" "Fresh Strawberry Mint Salad" "APPETIZER"   "83" "430" "120" "1-5" "3-7" "20-24" '{"S": "Vitamin C"}, {"S": "Vitamin A"}, {"S": "iron"}' \
  true \
  '{"S": "strawberry"}, {"S": "mint"}, {"S": "olive oil"}, {"S": "lemon"}' \
  "25" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" false "" false

add_menu_item "dish-002" "Grilled Salmon"              "MAIN_COURSE" "174" "430" "367" "33-37" "20-24" "0-2"  '{"S": "Vitamin D"}, {"S": "Vitamin B12"}, {"S": "omega-3"}' \
  true \
  '{"S": "salmon"}, {"S": "lemon"}, {"S": "herbs"}, {"S": "garlic butter"}' \
  "42" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" false "" false

add_menu_item "dish-003" "Chocolate Lava Cake"         "DESSERT"     "27" "430" "450" "7-9"  "22-24" "58-61" '{"S": "calcium"}, {"S": "iron"}' \
  false \
  '{"S": "chocolate"}, {"S": "butter"}, {"S": "eggs"}, {"S": "flour"}' \
  "18" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" false ""  false

add_menu_item "dish-007" "Bruschetta with Tomato & Basil" "APPETIZER" "156" "180" "160" "5-9"  "6-7"  "25-26" '{"S": "Vitamin C"}, {"S": "Vitamin K"}, {"S": "lycopene"}' \
  true \
  '{"S": "baguette"}, {"S": "tomato"}, {"S": "basil"}, {"S": "garlic"}, {"S": "olive oil"}' \
  "31" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" false "" false

add_menu_item "dish-008" "Creme Brulee"                "DESSERT"     "9"  "150" "310" "5-8"  "20-23" "32-34" '{"S": "calcium"}, {"S": "Vitamin A"}' \
  true \
  '{"S": "cream"}, {"S": "egg yolks"}, {"S": "sugar"}, {"S": "vanilla"}' \
  "22" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" false "" false

add_menu_item "dish-009" "Beef Tenderloin"             "MAIN_COURSE" "125" "450" "520" "46-50" "34-35" "0"  '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}' \
  true \
  '{"S": "beef tenderloin"}, {"S": "truffle butter"}, {"S": "thyme"}, {"S": "garlic"}' \
  "19" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" false "" false

add_menu_item "dish-010" "Mushroom Risotto"            "MAIN_COURSE" "48" "380" "390" "12-14" "14-17" "52-26" '{"S": "Vitamin D"}, {"S": "selenium"}, {"S": "folate"}' \
  true \
  '{"S": "arborio rice"}, {"S": "porcini mushrooms"}, {"S": "parmesan"}, {"S": "white wine"}' \
  "15" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" false "" false

add_menu_item "dish-011" "Seafood Paella"              "MAIN_COURSE" "193" "520" "503" "19-22" "34-27" "33-35" '{"S": "Vitamin C"}, {"S": "Vitamin A"}, {"S": "calcium"}, {"S": "iron"}' \
  true \
  '{"S": "rice"}, {"S": "shrimp"}, {"S": "mussels"}, {"S": "saffron"}, {"S": "bell pepper"}' \
  "13" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" false "" false

add_menu_item "dish-012" "Tiramisu"                    "DESSERT"     "62" "200" "410" "7-10"  "24-27" "44-48" '{"S": "calcium"}, {"S": "Vitamin A"}, {"S": "riboflavin"}' \
  true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' \
  "11" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" false "" false

echo "--- Popular Regular Dishes with isOnStop=true (for US_9 filter testing) ---"
add_menu_item "dish-016" "Truffle Arancini"            "APPETIZER"   "138" "220" "290" "8-10" "14-16" "32-35" '{"S": "Vitamin B2"}, {"S": "calcium"}, {"S": "selenium"}' \
  true \
  '{"S": "arborio rice"}, {"S": "truffle"}, {"S": "mozzarella"}, {"S": "breadcrumbs"}' \
  "21" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" false "" true

add_menu_item "dish-017" "Lamb Chops"                 "MAIN_COURSE" "7" "400" "580" "44-48" "38-42" "0-2" '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}' \
  true \
  '{"S": "lamb chops"}, {"S": "rosemary"}, {"S": "garlic"}, {"S": "mint sauce"}' \
  "14" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" false "" true

add_menu_item "dish-018" "Mango Sorbet"               "DESSERT"     "99"  "120" "140" "1-2"  "0-1"  "34-36" '{"S": "Vitamin C"}, {"S": "Vitamin A"}' \
  true \
  '{"S": "mango"}, {"S": "sugar"}, {"S": "lemon juice"}' \
  "17" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" false "" true

echo "--- Non-Popular Regular Dishes (orderCount < 10, isSpecial=false) ---"
add_menu_item "dish-004" "Caesar Salad"    "APPETIZER"   "171" "320" "290" "9-11"  "18-22" "20-25" '{"S": "Vitamin K"}, {"S": "Vitamin C"}, {"S": "calcium"}' \
  true \
  '{"S": "romaine"}, {"S": "parmesan"}, {"S": "croutons"}, {"S": "caesar dressing"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" false "" false

add_menu_item "dish-005" "Beef Steak"      "MAIN_COURSE" "34" "500" "610" "52-56" "42-43" "0"  '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B6"}, {"S": "Vitamin B12"}' \
  true \
  '{"S": "beef"}, {"S": "salt"}, {"S": "pepper"}, {"S": "rosemary"}' \
  "3" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" false "" false

add_menu_item "dish-006" "Tiramisu Lite"   "DESSERT"     "112"  "200" "320" "6-9"  "16-19" "38-41" '{"S": "calcium"}, {"S": "Vitamin A"}' \
  true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" false "" false

add_menu_item "dish-013" "Greek Salad"     "APPETIZER"   "188" "280" "210" "6-7"  "15-17" "14-18" '{"S": "Vitamin C"}, {"S": "Vitamin K"}, {"S": "calcium"}' \
  true \
  '{"S": "cucumber"}, {"S": "tomato"}, {"S": "feta"}, {"S": "olives"}, {"S": "oregano"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" false "" false

add_menu_item "dish-014" "Chicken Wrap"    "MAIN_COURSE" "53" "300" "340" "28-31" "11-13" "32-35" '{"S": "Vitamin B6"}, {"S": "niacin"}, {"S": "phosphorus"}' \
  true \
  '{"S": "chicken breast"}, {"S": "tortilla"}, {"S": "lettuce"}, {"S": "yogurt sauce"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" false "" false

add_menu_item "dish-015" "Panna Cotta"     "DESSERT"     "147"  "160" "250" "4-6"  "14-17" "30-31" '{"S": "calcium"}, {"S": "Vitamin A"}' \
  true \
  '{"S": "cream"}, {"S": "gelatin"}, {"S": "vanilla"}, {"S": "berry coulis"}' \
  "2" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" false "" false

add_menu_item "dish-019" "House Bread Basket"         "APPETIZER"   "21"  "150" "320" "8-9"  "6-7"  "58-60" '{"S": "folate"}, {"S": "Vitamin B1"}' \
  true \
  '{"S": "sourdough"}, {"S": "butter"}, {"S": "sea salt"}' \
  "1" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" false "" true

add_menu_item "dish-020" "Wagyu Beef Burger"          "MAIN_COURSE" "78" "550" "720" "48-52" "44-48" "32-35" '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}, {"S": "selenium"}' \
  true \
  '{"S": "wagyu beef"}, {"S": "brioche bun"}, {"S": "truffle mayo"}, {"S": "aged cheddar"}' \
  "2" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" false "" true

add_menu_item "dish-021" "Fruit Tart"                 "DESSERT"     "163"  "140" "220" "3-4"  "8-10" "34-36" '{"S": "Vitamin C"}, {"S": "Vitamin A"}, {"S": "calcium"}' \
  true \
  '{"S": "pastry shell"}, {"S": "custard"}, {"S": "seasonal fruit"}' \
  "9" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" false "" false

echo "--- Speciality Dishes per Location (isSpecial=true) ---"
# loc-001: 48 Rustaveli Avenue & 22 Chavchavadze Avenue combined
add_menu_item "dish-sp-101" "Rustaveli Lamb Stew"        "MAIN_COURSE" "13" "480" "480" "34-39" "22-23" "28-34" '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}, {"S": "Vitamin C"}' \
  true \
  '{"S": "lamb"}, {"S": "potato"}, {"S": "onion"}, {"S": "tomato"}, {"S": "Georgian spices"}' \
  "8" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" true "loc-001"  true

add_menu_item "dish-sp-102" "Churchkhela Parfait"        "DESSERT"     "196" "220" "370" "6-9"  "18-20" "48-53" '{"S": "calcium"}, {"S": "Vitamin E"}, {"S": "magnesium"}' \
  true \
  '{"S": "churchkhela"}, {"S": "cream"}, {"S": "walnut"}, {"S": "honey"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" true "loc-001"  false

add_menu_item "dish-sp-103" "Adjarian Khachapuri"        "APPETIZER"   "45" "400" "560" "18-23" "28-29" "55-61" '{"S": "calcium"}, {"S": "Vitamin A"}, {"S": "Vitamin B2"}' \
  true \
  '{"S": "dough"}, {"S": "sulguni cheese"}, {"S": "egg"}, {"S": "butter"}' \
  "9" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" true "loc-001"  false

add_menu_item "dish-sp-401" "Chavchavadze Duck Breast"   "MAIN_COURSE" "129" "420" "490" "38-42" "32-37" "8-13"  '{"S": "iron"}, {"S": "Vitamin B12"}, {"S": "niacin"}, {"S": "zinc"}' \
  true \
  '{"S": "duck breast"}, {"S": "cherry sauce"}, {"S": "thyme"}, {"S": "orange zest"}' \
  "9" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-001" false

add_menu_item "dish-sp-402" "Smoked Salmon Tartare"      "APPETIZER"   "87" "200" "280" "22-23" "18-21" "6-11"  '{"S": "Vitamin D"}, {"S": "omega-3"}, {"S": "Vitamin B12"}' \
  true \
  '{"S": "smoked salmon"}, {"S": "capers"}, {"S": "red onion"}, {"S": "dill"}, {"S": "cream cheese"}' \
  "6" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-001" true

add_menu_item "dish-sp-403" "Lavender Panna Cotta"       "DESSERT"     "56" "160" "240" "4-5"  "14-17" "28-29" '{"S": "calcium"}, {"S": "Vitamin A"}' \
  true \
  '{"S": "cream"}, {"S": "lavender"}, {"S": "honey"}, {"S": "berry compote"}' \
  "3" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" true "loc-001" false

# loc-002: 14 Baratashvili Street & 7 Kostava Street combined
add_menu_item "dish-sp-201" "Baratashvili Grilled Trout" "MAIN_COURSE" "167" "420" "380" "36-39" "18-23" "4-5"  '{"S": "Vitamin D"}, {"S": "Vitamin B12"}, {"S": "selenium"}, {"S": "omega-3"}' \
  true \
  '{"S": "trout"}, {"S": "tarragon"}, {"S": "walnut sauce"}, {"S": "lemon"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png" true "loc-002" false

add_menu_item "dish-sp-202" "Pkhali Trio"                "APPETIZER"   "104" "250" "190" "8-9"  "12-13" "20-22" '{"S": "Vitamin C"}, {"S": "Vitamin K"}, {"S": "folate"}, {"S": "iron"}' \
  true \
  '{"S": "spinach"}, {"S": "beetroot"}, {"S": "beans"}, {"S": "walnut"}, {"S": "garlic"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-002" true

add_menu_item "dish-sp-203" "Honey-Walnut Baklava"       "DESSERT"     "39" "180" "420" "6-8"  "22-24" "54-57" '{"S": "Vitamin E"}, {"S": "magnesium"}, {"S": "calcium"}' \
  true \
  '{"S": "phyllo dough"}, {"S": "walnut"}, {"S": "honey"}, {"S": "cinnamon"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-002" false

add_menu_item "dish-sp-501" "Kostava Truffle Tagliatelle" "MAIN_COURSE" "185" "380" "510" "16-17" "28-31" "48-51" '{"S": "calcium"}, {"S": "Vitamin B2"}, {"S": "selenium"}' \
  true \
  '{"S": "tagliatelle"}, {"S": "black truffle"}, {"S": "parmesan"}, {"S": "cream"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png" true "loc-002" false

add_menu_item "dish-sp-502" "Burrata & Heirloom Tomato"  "APPETIZER"   "16" "220" "260" "10-13" "20-22" "13-17" '{"S": "Vitamin C"}, {"S": "calcium"}, {"S": "lycopene"}' \
  true \
  '{"S": "burrata"}, {"S": "heirloom tomato"}, {"S": "basil oil"}, {"S": "sea salt"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" true "loc-002" false

add_menu_item "dish-sp-503" "Matcha Souffle"             "DESSERT"     "91" "170" "280" "8-11"  "12-15" "36-40" '{"S": "Vitamin K"}, {"S": "antioxidants"}, {"S": "calcium"}' \
  true \
  '{"S": "matcha"}, {"S": "egg whites"}, {"S": "sugar"}, {"S": "cream"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" true "loc-002" true

# loc-003: 9 Abashidze Street & 33 Pekini Avenue combined
add_menu_item "dish-sp-301" "Abashidze Mtsvadi"          "MAIN_COURSE" "158" "500" "580" "44-50" "38-39" "4-5"  '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}, {"S": "Vitamin B6"}' \
  true \
  '{"S": "pork"}, {"S": "onion"}, {"S": "tkemali"}, {"S": "pomegranate"}' \
  "11" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png" true "loc-003" false

add_menu_item "dish-sp-302" "Lobiani Flatbread"          "APPETIZER"   "75" "300" "330" "12-16" "8-9"  "52-53" '{"S": "folate"}, {"S": "iron"}, {"S": "Vitamin B1"}, {"S": "magnesium"}' \
  true \
  '{"S": "dough"}, {"S": "kidney beans"}, {"S": "onion"}, {"S": "coriander"}' \
  "8" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png" true "loc-003" false

add_menu_item "dish-sp-303" "Gozinaki Cheesecake"        "DESSERT"     "117" "200" "400" "7-8"  "24-29" "44-50" '{"S": "calcium"}, {"S": "Vitamin E"}, {"S": "magnesium"}' \
  true \
  '{"S": "cream cheese"}, {"S": "gozinaki"}, {"S": "honey"}, {"S": "walnut"}' \
  "5" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png" true "loc-003" true

add_menu_item "dish-sp-601" "Pekini Slow-Roast Pork Ribs" "MAIN_COURSE" "142" "600" "680" "48-51" "46-49" "6-9"  '{"S": "iron"}, {"S": "zinc"}, {"S": "Vitamin B12"}, {"S": "selenium"}' \
  true \
  '{"S": "pork ribs"}, {"S": "BBQ sauce"}, {"S": "garlic"}, {"S": "smoked paprika"}' \
  "10" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png" true "loc-003" false

add_menu_item "dish-sp-602" "Stuffed Vine Leaves"        "APPETIZER"   "38" "280" "290" "14-17" "12-19" "30-36" '{"S": "Vitamin C"}, {"S": "Vitamin K"}, {"S": "iron"}, {"S": "folate"}' \
  true \
  '{"S": "vine leaves"}, {"S": "rice"}, {"S": "minced meat"}, {"S": "herbs"}, {"S": "lemon"}' \
  "7" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png" true "loc-003" false

add_menu_item "dish-sp-603" "Rose & Pistachio Tart"      "DESSERT"     "193" "190" "350" "7-10"  "20-23" "40-43" '{"S": "Vitamin E"}, {"S": "magnesium"}, {"S": "calcium"}' \
  true \
  '{"S": "pastry"}, {"S": "pistachio cream"}, {"S": "rose water"}, {"S": "raspberry"}' \
  "4" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png" true "loc-003" false

echo ""
echo "Done!"
echo "Popular dishes (orderCount >= 10): dish-001..003, 007..012"
echo "Non-popular dishes: dish-004..006, 013..015"
echo "Speciality dishes per location: dish-sp-101..603 (3 per location, 3 locations)"