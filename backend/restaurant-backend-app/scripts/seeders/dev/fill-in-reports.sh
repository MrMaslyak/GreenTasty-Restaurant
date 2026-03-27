#!/bin/bash

source "$(dirname "$0")/../../auth-helper.sh"

if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Configuration
TABLE_NAME="Reports"
REGION="eu-north-1"

# Data Pools - Format: "LocationID:WaiterEmail:WaiterName"
PAIRS=(
  "loc-001:waiter1@restaurant.com:Waiter1 Test"
  "loc-002:waiter2@restaurant.com:Waiter2 Test"
  "loc-003:waiter3@restaurant.com:Waiter3 Test"
)

# Helper function for ratings (includes 10% chance for no feedback)
get_weighted_rating() {
  local rand=$(( (RANDOM % 100) + 1 ))

  if [ $rand -le 10 ]; then echo "NONE"
  elif [ $rand -le 55 ]; then echo 5
  elif [ $rand -le 82 ]; then echo 4
  elif [ $rand -le 93 ]; then echo 3
  elif [ $rand -le 97 ]; then echo 2
  else echo 1; fi
}

# Helper function for realistic order sums
get_weighted_order_sum() {
  local rand=$(( (RANDOM % 100) + 1 ))
  local dollars

  if [ $rand -le 50 ]; then dollars=$(( (RANDOM % 51) + 50 ))
  elif [ $rand -le 75 ]; then dollars=$(( (RANDOM % 40) + 10 ))
  elif [ $rand -le 90 ]; then dollars=$(( (RANDOM % 100) + 101 ))
  else dollars=$(( (RANDOM % 300) + 201 )); fi

  local cents=$(printf "%02d" $(( RANDOM % 100 )))
  echo "${dollars}.${cents}"
}

echo "Starting data generation for $TABLE_NAME in $REGION..."
echo "Visits per waiter per day: 1 to 3"
echo "------------------------------------------------------"

# Loop from March 1 to March 27
for DAY in {1..27}; do
  DAY_FORMATTED=$(printf "%02d" $DAY)
  DAILY_INSERT_COUNT=0

  # Iterate through EVERY waiter pair for this specific day
  for PAIR in "${PAIRS[@]}"; do

    LOCATION="${PAIR%%:*}"
    REMAINDER="${PAIR#*:}"
    WAITER_ID="${REMAINDER%%:*}"
    WAITER_NAME="${REMAINDER#*:}"

    # Randomly decide how many tables/visits this waiter had today (1 to 3)
    NUM_VISITS=$(( (RANDOM % 3) + 1 ))

    # Loop through each visit for this waiter
    for (( v=1; v<=NUM_VISITS; v++ )); do

      # Generate random times for this specific visit
      START_HOUR=$(( (RANDOM % 11) + 10 ))
      START_HOUR_FORMATTED=$(printf "%02d" $START_HOUR)

      END_HOUR=$(( START_HOUR + 1 ))
      END_HOUR_FORMATTED=$(printf "%02d" $END_HOUR)
      END_MIN="30"
      ORDER_MIN="45"

      DURATION=90
      ORDER_SUM=$(get_weighted_order_sum)

      # --- 1. HANDLE RESERVATION REPORT ---
      RATING_RES=$(get_weighted_rating)
      if [ "$RATING_RES" == "NONE" ]; then
        FEEDBACK_LINE_RES=""
      else
        FEEDBACK_LINE_RES="\"feedbackRating\": {\"N\": \"${RATING_RES}\"},"
      fi

      RES_JSON=$(cat <<EOF
{
  "locationId": {"S": "${LOCATION}"},
  "timestamp": {"S": "2026-03-${DAY_FORMATTED}T${END_HOUR_FORMATTED}:${END_MIN}:00Z"},
  "reportType": {"S": "RESERVATION"},
  ${FEEDBACK_LINE_RES}
  "reservationDuration": {"N": "${DURATION}"},
  "waiterId": {"S": "${WAITER_ID}"},
  "waiterName": {"S": "${WAITER_NAME}"}
}
EOF
)
      aws dynamodb put-item --region $REGION --table-name $TABLE_NAME --item "$RES_JSON"
      ((DAILY_INSERT_COUNT++))


      # --- 2. HANDLE ORDER REPORT ---
      RATING_ORD=$(get_weighted_rating)
      if [ "$RATING_ORD" == "NONE" ]; then
        FEEDBACK_LINE_ORD=""
      else
        FEEDBACK_LINE_ORD="\"feedbackRating\": {\"N\": \"${RATING_ORD}\"},"
      fi

      ORD_JSON=$(cat <<EOF
{
  "locationId": {"S": "${LOCATION}"},
  "timestamp": {"S": "2026-03-${DAY_FORMATTED}T${START_HOUR_FORMATTED}:${ORDER_MIN}:00Z"},
  "reportType": {"S": "ORDER"},
  ${FEEDBACK_LINE_ORD}
  "orderSum": {"N": "${ORDER_SUM}"},
  "waiterId": {"S": "${WAITER_ID}"},
  "waiterName": {"S": "${WAITER_NAME}"}
}
EOF
)
      aws dynamodb put-item --region $REGION --table-name $TABLE_NAME --item "$ORD_JSON"
      ((DAILY_INSERT_COUNT++))

    done
  done

  echo "Inserted $DAILY_INSERT_COUNT items for 2026-03-$DAY_FORMATTED"
done

echo "✅ Database seeding complete!"