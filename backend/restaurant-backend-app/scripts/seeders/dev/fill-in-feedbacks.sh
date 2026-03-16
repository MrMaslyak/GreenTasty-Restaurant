#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

TABLE_NAME="dev-Feedback"

echo "Adding feedbacks to $TABLE_NAME..."

add_feedback() {
    local FEEDBACK_ID=$1
    local RESERVATION_ID=$2
    local LOCATION_ID=$3
    local FIRST_NAME=$4
    local LAST_NAME=$5
    local TYPE=$6
    local RATING=$7
    local COMMENT=$8
    local IS_ANONYMOUS=$9
    local IS_MODERATED=${10}
    local AVATAR_URL=${11}
    local CREATED_AT=${12}

    echo "  -> $FEEDBACK_ID | $LOCATION_ID | $TYPE | rating=$RATING | date=$CREATED_AT..."

    local ITEM_JSON="
        \"feedbackId\": {\"S\": \"$FEEDBACK_ID\"},
        \"reservationId\": {\"S\": \"$RESERVATION_ID\"},
        \"locationId\": {\"S\": \"$LOCATION_ID\"},
        \"type\": {\"S\": \"$TYPE\"},
        \"rating\": {\"N\": \"$RATING\"},
        \"isAnonymous\": {\"BOOL\": $IS_ANONYMOUS},
        \"isModerated\": {\"BOOL\": $IS_MODERATED},
        \"createdAt\": {\"S\": \"$CREATED_AT\"}
    "

    if [ "$IS_ANONYMOUS" = "false" ] && [ -n "$FIRST_NAME" ] && [ -n "$LAST_NAME" ]; then
        ITEM_JSON="$ITEM_JSON, \"firstName\": {\"S\": \"$FIRST_NAME\"}, \"lastName\": {\"S\": \"$LAST_NAME\"}"

        if [ -n "$AVATAR_URL" ]; then
            ITEM_JSON="$ITEM_JSON, \"avatarUrl\": {\"S\": \"$AVATAR_URL\"}"
        fi
    fi

    if [ -n "$COMMENT" ]; then
        ITEM_JSON="$ITEM_JSON, \"comment\": {\"S\": \"$COMMENT\"}"
    fi

    aws dynamodb put-item \
        --table-name "$TABLE_NAME" \
        --item "{$ITEM_JSON}" > /dev/null 2>&1

    [ $? -eq 0 ] && echo "     ✓ Success" || echo "     ! Failed to add $FEEDBACK_ID"
}

# Format: add_feedback <feedbackId> <reservationId> <locationId> <firstName> <lastName> <type> <rating> <comment> <isAnonymous> <isModerated> <avatarUrl> <createdAt>

echo "--- Location 1 ---"
add_feedback "fb-101" "res-101" "loc-001" "Alice"   "Johnson"  "SERVICE_QUALITY"    "5" "The waiter was fantastic and very attentive! They made sure our water glasses were never empty throughout the evening. We also got excellent recommendations for the wine pairing. It truly made our anniversary dinner special." false true "customers/customer_1.png" "2026-03-10T19:30:00Z"
add_feedback "fb-102" "res-102" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "3" "" true true "customers/customer_1.png" "2026-03-09T12:15:00Z"
add_feedback "fb-103" "res-103" "loc-001" "Bob"     "Smith"    "CUISINE_EXPERIENCE" "4" "The steak was good but slightly undercooked for my taste. I asked for medium-well, but it came out closer to medium-rare. The side dishes, however, were absolutely delicious and saved the meal. I might try the chicken next time instead." false true "customers/customer_1.png" "2026-03-08T20:00:00Z"
add_feedback "fb-104" "res-104" "loc-001" ""        ""         "SERVICE_QUALITY"    "2" "Waited 30 minutes just to get the menu. The restaurant did not even seem that busy, which made the delay very frustrating. Once we finally ordered, the food took another hour to arrive. I expect much better organization for these prices." true true "customers/customer_1.png" "2026-03-05T18:45:00Z"
add_feedback "fb-105" "res-105" "loc-001" "Carol"   "Williams" "CUISINE_EXPERIENCE" "5" "Absolutely flawless dishes. The chef is amazing! Every single course was beautifully plated and bursting with flavor. The dessert menu is also a must-try for anyone visiting. I cannot wait to bring my family here." false true "customers/customer_1.png" "2026-03-01T21:10:00Z"
add_feedback "fb-106" "res-106" "loc-001" "David"   "Brown"    "SERVICE_QUALITY"    "4" "Friendly staff and cozy atmosphere. The lighting was perfectly dimmed for a relaxing evening out. Our server was very polite and checked on us just the right amount of times. A wonderful spot for a quiet weekend dinner." false true "customers/customer_1.png" "2026-02-28T19:00:00Z"
add_feedback "fb-107" "res-107" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "5" "Best meal I have had in Tbilisi! The flavors were incredibly rich and authentic. You can really tell they use fresh, high-quality local ingredients. I highly recommend making a reservation in advance because this place is a gem." true true "customers/customer_1.png" "2026-02-25T13:30:00Z"
add_feedback "fb-108" "res-101" "loc-001" "Emma"    "Jones"    "SERVICE_QUALITY"    "1" "Incredibly rude waiter, will not come back. He rolled his eyes when we asked for a menu modification due to allergies. The entire interaction felt rushed and highly unprofessional. Dining out should not feel like an inconvenience to the staff." false false "customers/customer_1.png" "2026-02-20T20:20:00Z"
add_feedback "fb-401" "res-401" "loc-001" "Paul"    "Martin"   "CUISINE_EXPERIENCE" "5" "Duck breast was cooked to perfection! It had a wonderful crispy skin while remaining tender and juicy on the inside. The cherry reduction served alongside it complemented the meat beautifully. This dish alone is worth the visit." false true "customers/customer_1.png" "2026-02-15T19:45:00Z"
add_feedback "fb-402" "res-402" "loc-001" ""        ""         "SERVICE_QUALITY"    "4" "Attentive staff and beautiful interior. The decor feels very modern yet still warm and inviting. Our empty plates were cleared almost immediately after we finished. It is a great environment for both casual lunches and business meetings." true true "customers/customer_1.png" "2026-02-10T12:00:00Z"
add_feedback "fb-403" "res-403" "loc-001" "Quinn"   "Thompson" "CUISINE_EXPERIENCE" "3" "Good food but portion sizes were too small. I left feeling like I needed to go grab a slice of pizza afterward. The taste was definitely there, but the value for money just isn't right. They need to either lower the prices or increase the serving sizes." false true "customers/customer_1.png" "2026-02-05T21:00:00Z"
add_feedback "fb-404" "res-404" "loc-001" "Rachel"  "Moore"    "SERVICE_QUALITY"    "5" "The manager personally checked on us. Wonderful! It is rare to see management so actively involved in the dining room. It made us feel very valued as customers. We will be telling all our friends about the stellar hospitality here." false true "customers/customer_1.png" "2026-01-28T18:30:00Z"
add_feedback "fb-405" "res-405" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "4" "Fresh ingredients, creative presentation. The chefs here clearly treat their food like art. Even a simple salad looked like it belonged in a culinary magazine. The taste completely matched the beautiful visuals." true true "customers/customer_1.png" "2026-01-20T13:15:00Z"
add_feedback "fb-406" "res-406" "loc-001" "Sam"     "Lee"      "SERVICE_QUALITY"    "2" "Had to ask three times for the bill. We had finished our drinks and were just sitting there for over twenty minutes. It completely ruined what was otherwise a decent meal. Service needs a major overhaul when the place gets busy." false false "customers/customer_1.png" "2026-01-15T20:45:00Z"
add_feedback "fb-407" "res-401" "loc-001" ""        ""         "CUISINE_EXPERIENCE" "5" "Truffle pasta was divine, best in the city. The aroma hit the table before the plate even did. The pasta was perfectly al dente and the sauce was incredibly creamy without being too heavy. I will be dreaming about this dish for weeks." true true "customers/customer_1.png" "2026-01-10T19:00:00Z"

echo "--- Location 2: 14 Baratashvili Street ---"
add_feedback "fb-201" "res-201" "loc-002" "Frank"   "Garcia"   "SERVICE_QUALITY"    "1" "The waiter was slow and impolite! We had to flag someone down just to get water for the table. When the food finally arrived, no apologies were made for the extreme delay. Completely unacceptable level of service for a Tuesday evening." false false "customers/customer_2.png" "2026-03-09T20:15:00Z"
add_feedback "fb-202" "res-202" "loc-002" ""        ""         "CUISINE_EXPERIENCE" "5" "Best lava cake I have ever had! The chocolate center was warm, rich, and flowed perfectly when cut. It paired excellently with the vanilla bean ice cream on the side. I will come back just for the dessert menu." true true "customers/customer_2.png" "2026-03-07T21:30:00Z"
add_feedback "fb-203" "res-203" "loc-002" ""        ""         "SERVICE_QUALITY"    "5" "The host was incredibly welcoming and sweet. She greeted us with a massive smile and seated us right away despite us not having a reservation. It set a wonderfully positive tone for the rest of the evening. Great first impression!" true true "customers/customer_2.png" "2026-03-04T18:00:00Z"
add_feedback "fb-204" "res-204" "loc-002" "Grace"   "Martinez" "CUISINE_EXPERIENCE" "1" "Pasta was salty and cold. Very disappointed. I took two bites and honestly could not eat the rest of it. When I mentioned it to the server, they just shrugged and walked away. I expected much better quality control." false true "customers/customer_2.png" "2026-03-02T19:45:00Z"
add_feedback "fb-205" "res-205" "loc-002" "Henry"   "Davis"    "SERVICE_QUALITY"    "4" "Nice place, very clean tables and fast service. We were on a tight schedule for our lunch break, and they accommodated us perfectly. The food arrived piping hot within fifteen minutes of ordering. A very reliable spot for a quick bite." false false "customers/customer_2.png" "2026-02-27T12:30:00Z"
add_feedback "fb-206" "res-206" "loc-002" ""        ""         "CUISINE_EXPERIENCE" "4" "Great variety on the menu, fresh ingredients. It was actually hard to choose because everything sounded so appetizing. I ended up getting the seasonal special, and it did not disappoint. I love that they update their offerings regularly." true true "customers/customer_2.png" "2026-02-22T20:00:00Z"
add_feedback "fb-207" "res-207" "loc-002" "Isabelle" "Wilson"  "SERVICE_QUALITY"    "5" "Exceptional service from start to finish. Our waiter anticipated our needs before we even had to ask. The recommendations for the appetizers were spot on. This is the gold standard of how a restaurant should be run." false true "customers/customer_2.png" "2026-02-18T19:15:00Z"
add_feedback "fb-208" "res-201" "loc-002" "James"   "Taylor"   "CUISINE_EXPERIENCE" "3" "Food was decent but nothing extraordinary. It tasted fine, but lacked that special wow factor you want when dining out. The plating was a bit messy, and the flavors were somewhat bland. It is okay for a quick meal, but not for a special occasion." false true "customers/customer_2.png" "2026-02-12T13:45:00Z"
add_feedback "fb-501" "res-501" "loc-002" "Tina"    "Clark"    "CUISINE_EXPERIENCE" "5" "Avocado toast was fresh and beautifully presented. The sourdough bread had the perfect crunch to it. They added some microgreens and a dash of chili flakes that really elevated the flavor. A fantastic way to start the morning." false true "customers/customer_2.png" "2026-02-08T09:30:00Z"
add_feedback "fb-502" "res-502" "loc-002" ""        ""         "SERVICE_QUALITY"    "4" "Smooth and pleasant dining experience. The background music was kept at a respectful volume so we could actually hear each other talk. The pacing between courses was also perfectly timed. A very well-managed establishment." true true "customers/customer_2.png" "2026-02-01T19:00:00Z"
add_feedback "fb-503" "res-503" "loc-002" "Uma"     "Lewis"    "CUISINE_EXPERIENCE" "2" "Fish and chips were greasy and overpriced. The batter was soggy underneath the fish, which completely ruined the texture. The fries also tasted like they had been sitting under a heat lamp for an hour. Definitely not worth the premium price tag." false true "customers/customer_2.png" "2026-01-25T18:15:00Z"
add_feedback "fb-504" "res-504" "loc-002" "Alice"   "Johnson"  "SERVICE_QUALITY"    "5" "Staff went above and beyond for my birthday dinner. They brought out a complimentary slice of cake with a candle without me even asking. The whole team came over to wish me well. It made my night incredibly special and memorable." false true "customers/customer_2.png" "2026-01-18T20:30:00Z"
add_feedback "fb-505" "res-505" "loc-002" ""        ""         "CUISINE_EXPERIENCE" "4" "Great coffee and pastries in the morning. The espresso was perfectly pulled, not bitter at all. The almond croissant was flaky, buttery, and fresh out of the oven. This has easily become my new favorite breakfast spot in the neighborhood." true true "customers/customer_2.png" "2026-01-12T08:45:00Z"
add_feedback "fb-506" "res-501" "loc-002" "Bob"     "Smith"    "SERVICE_QUALITY"    "3" "Average service, took long to take our order. We sat with our menus closed for quite a while before anyone noticed us. The food was okay, but the slow start left a bad taste in our mouths. They seem to be understaffed during peak hours." false true "customers/customer_2.png" "2026-01-05T19:20:00Z"

echo "--- Location 3: 9 Abashidze Street ---"
add_feedback "fb-301" "res-301" "loc-003" "Kate"    "Anderson" "CUISINE_EXPERIENCE" "5" "The mtsvadi was perfectly seasoned, outstanding! The meat was incredibly tender and had that authentic smoky flavor from the grill. The side of tkemali sauce complimented it beautifully. A fantastic representation of traditional Georgian cuisine." false true "customers/customer_3.png" "2026-03-10T20:00:00Z"
add_feedback "fb-302" "res-302" "loc-003" ""        ""         "SERVICE_QUALITY"    "4" "Quick and professional service. The staff moves efficiently without making you feel rushed out the door. My water glass was magically refilled every time I looked away. Highly efficient operation they have running here." true true "customers/customer_3.png" "2026-03-08T13:00:00Z"
add_feedback "fb-303" "res-303" "loc-003" "Liam"    "Thomas"   "CUISINE_EXPERIENCE" "2" "The soup was lukewarm and lacked flavour. It tasted like it came straight out of a can and was microwaved poorly. I had to ask for extra salt and pepper just to make it edible. Very underwhelming for a highly rated restaurant." false true "customers/customer_3.png" "2026-03-06T19:45:00Z"
add_feedback "fb-304" "res-304" "loc-003" ""        ""         "SERVICE_QUALITY"    "5" "Waiter remembered my allergy without me reminding him. I had mentioned it during a visit three weeks ago, and he recognized me immediately. That level of attention to detail is incredibly rare and deeply appreciated. I felt very safe eating here." true true "customers/customer_3.png" "2026-03-03T20:15:00Z"
add_feedback "fb-305" "res-305" "loc-003" "Mia"     "Jackson"  "CUISINE_EXPERIENCE" "4" "Lovely Georgian fusion dishes, will return. They managed to take classic recipes and give them a really fun, modern twist. The presentation was gorgeous, and the flavors were bold and exciting. Cannot wait to see what they add to the menu next." false true "customers/customer_3.png" "2026-02-26T18:30:00Z"
add_feedback "fb-306" "res-306" "loc-003" "Noah"    "White"    "SERVICE_QUALITY"    "3" "Service was okay, nothing special. The waiter did his job but was not particularly engaging or friendly. We got exactly what we ordered, but there was no real hospitality or warmth. It was a purely transactional experience." false true "customers/customer_3.png" "2026-02-21T14:00:00Z"
add_feedback "fb-307" "res-307" "loc-003" ""        ""         "CUISINE_EXPERIENCE" "5" "Every dish was a masterpiece. Highly recommend! From the starters to the dessert, the entire meal was a culinary journey. The chef clearly puts a lot of passion into crafting the menu. Do yourself a favor and book a table here." true true "customers/customer_3.png" "2026-02-16T21:00:00Z"
add_feedback "fb-308" "res-301" "loc-003" "Olivia"  "Harris"   "SERVICE_QUALITY"    "1" "Order was wrong twice and no apology given. First, they brought me chicken instead of beef. Then, they forgot my side dish entirely. The complete lack of accountability from the staff was the most frustrating part of the night." false false "customers/customer_3.png" "2026-02-11T19:30:00Z"
add_feedback "fb-601" "res-601" "loc-003" "Carol"   "Williams" "CUISINE_EXPERIENCE" "5" "Khinkali were juicy and full of flavour, authentic! The dough was the perfect thickness, not too heavy but strong enough to hold the broth. Taking that first bite was pure heaven. Easily the best I have had in the entire city." false true "customers/customer_3.png" "2026-02-06T18:45:00Z"
add_feedback "fb-602" "res-602" "loc-003" ""        ""         "SERVICE_QUALITY"    "5" "Warm Georgian hospitality at its finest. From the moment we walked in, we were treated like old friends. The host even offered us a complimentary shot of chacha to welcome us. A truly authentic and heartwarming experience." true true "customers/customer_3.png" "2026-02-02T20:00:00Z"
add_feedback "fb-603" "res-603" "loc-003" "David"   "Brown"    "CUISINE_EXPERIENCE" "4" "Chakapuli was seasonal and tasted homemade. The balance of the sour plums and tarragon was executed flawlessly. It reminded me of the kind of slow-cooked meals my grandmother used to make. Comfort food at its absolute peak." false true "customers/customer_3.png" "2026-01-28T13:30:00Z"
add_feedback "fb-604" "res-604" "loc-003" "Emma"    "Jones"    "SERVICE_QUALITY"    "3" "Decent service but the wait was longer than expected. We waited nearly forty-five minutes for our main courses to arrive. The waiter did apologize, but it still disrupted the flow of our evening. The food was good, but the kitchen needs to be faster." false true "customers/customer_3.png" "2026-01-22T19:15:00Z"
add_feedback "fb-605" "res-605" "loc-003" ""        ""         "CUISINE_EXPERIENCE" "5" "Rose and pistachio tart was an incredible dessert! The floral notes of the rose were delicate and not overpowering at all. The crushed pistachios added a wonderful crunch to the smooth filling. A brilliant way to end a heavy meal." true true "customers/customer_3.png" "2026-01-16T21:30:00Z"
add_feedback "fb-606" "res-606" "loc-003" "Frank"   "Garcia"   "SERVICE_QUALITY"    "4" "Staff were friendly and accommodating with our group. We had a large party of ten, and they handled the chaos beautifully. All of our meals came out at the exact same time, piping hot. That takes a lot of coordination and skill from the kitchen." false true "customers/customer_3.png" "2026-01-09T18:00:00Z"
add_feedback "fb-607" "res-601" "loc-003" ""        ""         "CUISINE_EXPERIENCE" "1" "Lobiani was dry and served cold. Very disappointing. The bean filling tasted old, and the dough was tough and chewy. It felt like it had been sitting out for hours before being served to us. I definitely would not recommend ordering it." true false "customers/customer_3.png" "2026-01-03T14:45:00Z"

add_feedback "fb-109" "res-109" "loc-001" "Sophie"   "Miller"   "SERVICE_QUALITY"    "4" "The staff was friendly and made us feel welcome. Our server checked in often and made sure we had everything we needed. The only downside was a bit of a wait for our drinks, but overall a pleasant experience." false true "customers/customer_1.png" "2026-03-11T18:00:00Z"
add_feedback "fb-110" "res-110" "loc-001" "Ethan"    "Evans"    "CUISINE_EXPERIENCE" "2" "The pasta was bland and overcooked. I expected more flavor and freshness. The salad was decent, but nothing special. I probably won’t order the pasta again." false true "customers/customer_1.png" "2026-03-10T14:30:00Z"
add_feedback "fb-111" "res-111" "loc-001" "Lucas"    "Walker"   "SERVICE_QUALITY"    "5" "Amazing service! Our waiter was knowledgeable and made great suggestions. The atmosphere was cozy and perfect for our group. Will definitely return." false true "customers/customer_1.png" "2026-03-09T19:00:00Z"
add_feedback "fb-112" "res-112" "loc-001" "Ella"     "Young"    "CUISINE_EXPERIENCE" "3" "The soup was good but the bread was stale. I liked the flavors, but the texture was off. The dessert was the highlight of the meal." false true "customers/customer_1.png" "2026-03-08T12:45:00Z"
add_feedback "fb-113" "res-113" "loc-001" "Mason"    "King"     "SERVICE_QUALITY"    "1" "Very slow service. We waited almost an hour for our food and the staff seemed overwhelmed. Not a good experience for a busy night." false false "customers/customer_1.png" "2026-03-07T20:30:00Z"
add_feedback "fb-114" "res-114" "loc-001" "Ava"      "Scott"    "CUISINE_EXPERIENCE" "5" "Delicious food and beautiful presentation. The chef clearly cares about quality. The flavors were balanced and the portions generous." false true "customers/customer_1.png" "2026-03-06T18:15:00Z"
add_feedback "fb-115" "res-115" "loc-001" "Jack"     "Green"    "SERVICE_QUALITY"    "3" "Service was average. The staff was polite but not very attentive. We had to ask for refills several times." false true "customers/customer_1.png" "2026-03-05T21:00:00Z"
add_feedback "fb-116" "res-116" "loc-001" "Chloe"    "Baker"    "CUISINE_EXPERIENCE" "4" "Great flavors and fresh ingredients. The main course was excellent, but the appetizer was a bit salty." false true "customers/customer_1.png" "2026-03-04T19:30:00Z"
add_feedback "fb-117" "res-117" "loc-001" "Benjamin" "Hill"     "SERVICE_QUALITY"    "2" "The staff seemed distracted and forgot our order. We had to remind them twice. Not the best experience." false false "customers/customer_1.png" "2026-03-03T18:00:00Z"
add_feedback "fb-118" "res-118" "loc-001" "Grace"    "Adams"    "CUISINE_EXPERIENCE" "5" "Outstanding meal! Every dish was flavorful and perfectly cooked. Highly recommend the dessert menu." false true "customers/customer_1.png" "2026-03-02T20:45:00Z"
add_feedback "fb-119" "res-119" "loc-001" "Matthew"  "Nelson"   "SERVICE_QUALITY"    "4" "Good service, but the staff was a bit rushed. They handled the busy night well, but forgot our extra napkins." false true "customers/customer_1.png" "2026-03-01T19:15:00Z"
add_feedback "fb-120" "res-120" "loc-001" "Zoe"      "Carter"   "CUISINE_EXPERIENCE" "3" "The food was decent, but nothing stood out. The dessert was the best part of the meal." false true "customers/customer_1.png" "2026-02-28T21:30:00Z"
add_feedback "fb-121" "res-121" "loc-001" "Oliver"   "Mitchell" "SERVICE_QUALITY"    "5" "Excellent service and friendly staff. They made us feel welcome and took care of all our needs." false true "customers/customer_1.png" "2026-02-27T18:45:00Z"
add_feedback "fb-122" "res-122" "loc-001" "Lily"     "Perez"    "CUISINE_EXPERIENCE" "2" "The main course was cold and lacked flavor. The salad was fresh, but the rest was disappointing." false true "customers/customer_1.png" "2026-02-26T20:00:00Z"
add_feedback "fb-209" "res-209" "loc-002" "Daniel"   "Roberts"  "SERVICE_QUALITY"    "3" "Service was okay, but nothing special. The staff was polite but not very attentive." false true "customers/customer_2.png" "2026-03-11T19:00:00Z"
add_feedback "fb-210" "res-210" "loc-002" "Mia"      "Turner"    "CUISINE_EXPERIENCE" "4" "Tasty food and creative presentation. The dessert was especially good." false true "customers/customer_2.png" "2026-03-10T13:30:00Z"
add_feedback "fb-211" "res-211" "loc-002" "Logan"    "Phillips"  "SERVICE_QUALITY"    "2" "Staff seemed overwhelmed and forgot our order. We had to wait a long time." false false "customers/customer_2.png" "2026-03-09T20:45:00Z"
add_feedback "fb-212" "res-212" "loc-002" "Harper"   "Campbell"  "CUISINE_EXPERIENCE" "5" "Amazing flavors and fresh ingredients. The chef is very talented." false true "customers/customer_2.png" "2026-03-08T18:15:00Z"
add_feedback "fb-213" "res-213" "loc-002" "Elijah"   "Parker"    "SERVICE_QUALITY"    "4" "Friendly staff and quick service. We enjoyed our meal and will return." false true "customers/customer_2.png" "2026-03-07T21:00:00Z"
add_feedback "fb-214" "res-214" "loc-002" "Emily"    "Edwards"   "CUISINE_EXPERIENCE" "3" "The food was good, but the portions were small. The dessert was excellent." false true "customers/customer_2.png" "2026-03-06T19:30:00Z"
add_feedback "fb-215" "res-215" "loc-002" "Aiden"    "Collins"   "SERVICE_QUALITY"    "1" "Very slow service and rude staff. We will not be coming back." false false "customers/customer_2.png" "2026-03-05T20:00:00Z"
add_feedback "fb-216" "res-216" "loc-002" "Charlotte" "Stewart"   "CUISINE_EXPERIENCE" "5" "Delicious food and great atmosphere. Highly recommend the chef’s special." false true "customers/customer_2.png" "2026-03-04T18:45:00Z"
add_feedback "fb-217" "res-217" "loc-002" "William"  "Morris"    "SERVICE_QUALITY"    "4" "Good service, but the staff was a bit rushed. They handled the busy night well." false true "customers/customer_2.png" "2026-03-03T19:15:00Z"
add_feedback "fb-218" "res-218" "loc-002" "Sofia"    "Murphy"    "CUISINE_EXPERIENCE" "2" "The main course was cold and lacked flavor. The salad was fresh, but the rest was disappointing." false true "customers/customer_2.png" "2026-03-02T20:30:00Z"
add_feedback "fb-219" "res-219" "loc-002" "James"    "Cook"      "SERVICE_QUALITY"    "5" "Excellent service and friendly staff. They made us feel welcome and took care of all our needs." false true "customers/customer_2.png" "2026-03-01T18:00:00Z"
add_feedback "fb-220" "res-220" "loc-002" "Amelia"   "Bell"      "CUISINE_EXPERIENCE" "3" "The food was decent, but nothing stood out. The dessert was the best part of the meal." false true "customers/customer_2.png" "2026-02-28T21:30:00Z"
add_feedback "fb-221" "res-221" "loc-002" "Henry"    "Ward"      "SERVICE_QUALITY"    "4" "Good service, but the staff was a bit rushed. They handled the busy night well, but forgot our extra napkins." false true "customers/customer_2.png" "2026-02-27T19:15:00Z"
add_feedback "fb-222" "res-222" "loc-002" "Isabella" "Watson"    "CUISINE_EXPERIENCE" "5" "Outstanding meal! Every dish was flavorful and perfectly cooked. Highly recommend the dessert menu." false true "customers/customer_2.png" "2026-02-26T20:45:00Z"
add_feedback "fb-309" "res-309" "loc-003" "Alexander" "Brooks"   "SERVICE_QUALITY"    "3" "Service was average. The staff was polite but not very attentive. We had to ask for refills several times." false true "customers/customer_3.png" "2026-03-11T18:30:00Z"
add_feedback "fb-310" "res-310" "loc-003" "Madison"   "Kelly"    "CUISINE_EXPERIENCE" "4" "Great flavors and fresh ingredients. The main course was excellent, but the appetizer was a bit salty." false true "customers/customer_3.png" "2026-03-10T19:45:00Z"
add_feedback "fb-311" "res-311" "loc-003" "Sebastian" "Reed"     "SERVICE_QUALITY"    "2" "The staff seemed distracted and forgot our order. We had to remind them twice. Not the best experience." false false "customers/customer_3.png" "2026-03-09T20:00:00Z"
add_feedback "fb-312" "res-312" "loc-003" "Scarlett"  "Howard"   "CUISINE_EXPERIENCE" "5" "Outstanding meal! Every dish was flavorful and perfectly cooked. Highly recommend the dessert menu." false true "customers/customer_3.png" "2026-03-08T21:15:00Z"
add_feedback "fb-313" "res-313" "loc-003" "David"     "Peterson" "SERVICE_QUALITY"    "4" "Good service, but the staff was a bit rushed. They handled the busy night well, but forgot our extra napkins." false true "customers/customer_3.png" "2026-03-07T19:30:00Z"
add_feedback "fb-314" "res-314" "loc-003" "Victoria"  "Cooper"   "CUISINE_EXPERIENCE" "3" "The food was decent, but nothing stood out. The dessert was the best part of the meal." false true "customers/customer_3.png" "2026-03-06T20:45:00Z"
add_feedback "fb-315" "res-315" "loc-003" "Joseph"    "Richardson" "SERVICE_QUALITY"    "5" "Excellent service and friendly staff. They made us feel welcome and took care of all our needs." false true "customers/customer_3.png" "2026-03-05T18:00:00Z"
add_feedback "fb-316" "res-316" "loc-003" "Penelope"  "Bailey"   "CUISINE_EXPERIENCE" "2" "The main course was cold and lacked flavor. The salad was fresh, but the rest was disappointing." false true "customers/customer_3.png" "2026-03-04T19:15:00Z"
add_feedback "fb-317" "res-317" "loc-003" "Samuel"    "Morgan"   "SERVICE_QUALITY"    "4" "Good service, but the staff was a bit rushed. They handled the busy night well." false true "customers/customer_3.png" "2026-03-03T20:30:00Z"
add_feedback "fb-318" "res-318" "loc-003" "Layla"     "Wright"   "CUISINE_EXPERIENCE" "5" "Delicious food and great atmosphere. Highly recommend the chef’s special." false true "customers/customer_3.png" "2026-03-02T21:00:00Z"
add_feedback "fb-319" "res-319" "loc-003" "Owen"      "Harris"   "SERVICE_QUALITY"    "3" "Service was okay, but nothing special. The staff was polite but not very attentive." false true "customers/customer_3.png" "2026-03-01T19:45:00Z"
add_feedback "fb-320" "res-320" "loc-003" "Aria"      "Wood"     "CUISINE_EXPERIENCE" "4" "Tasty food and creative presentation. The dessert was especially good." false true "customers/customer_3.png" "2026-02-28T18:30:00Z"
add_feedback "fb-321" "res-321" "loc-003" "Wyatt"     "Bennett"  "SERVICE_QUALITY"    "2" "Staff seemed overwhelmed and forgot our order. We had to wait a long time." false false "customers/customer_3.png" "2026-02-27T20:00:00Z"
add_feedback "fb-322" "res-322" "loc-003" "Hazel"     "Gray"     "CUISINE_EXPERIENCE" "5" "Amazing flavors and fresh ingredients. The chef is very talented." false true "customers/customer_3.png" "2026-02-26T21:15:00Z"

echo "Done! Total: 87 feedbacks added."