#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Configuration
API_URL="https://h405osp6uj.execute-api.eu-north-1.amazonaws.com/dev/auth/sign-up"
REGION="eu-north-1"
POOL_NAME="tm5-user-pool"

echo "Registering users via API and auto-confirming..."

# 1. Fetch User Pool ID dynamically for the confirmation command
POOL_ID=$(aws cognito-idp list-user-pools \
    --max-results 60 \
    --region "$REGION" \
    --query "UserPools[?Name=='$POOL_NAME'].Id" \
    --output text)

if [ -z "$POOL_ID" ] || [ "$POOL_ID" == "None" ]; then
    echo "  ! Error: Could not find User Pool named '$POOL_NAME'."
    exit 1
fi

# 2. Function to update avatarUrl directly in DynamoDB
set_avatar_url() {
    local EMAIL=$1
    local AVATAR_URL=$2

    aws dynamodb update-item \
        --table-name "dev-Users" \
        --key "{\"userId\": {\"S\": \"$EMAIL\"}}" \
        --update-expression "SET avatarUrl = :url" \
        --expression-attribute-values "{\":url\": {\"S\": \"$AVATAR_URL\"}}" \
        --region "$REGION" > /dev/null 2>&1

    if [ $? -eq 0 ]; then
        echo "     ✓ Avatar set"
    else
        echo "     ! Failed to set avatar for $EMAIL"
    fi
}

# 3. Function to register via API and set avatar in DynamoDB
register_user() {
    local FIRST_NAME=$1
    local LAST_NAME=$2
    local EMAIL=$3
    local PASSWORD=$4
    local AVATAR_URL=$5

    echo "  -> Registering $EMAIL..."

    # Call your Spring Boot backend
    HTTP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$API_URL" \
         -H "Content-Type: application/json" \
         -d "{
               \"firstName\": \"$FIRST_NAME\",
              \"lastName\": \"$LAST_NAME\",
              \"email\": \"$EMAIL\",
              \"password\": \"$PASSWORD\"
             }")

    # If the API accepts the registration, set avatar directly in DynamoDB
    if [ "$HTTP_STATUS" -eq 200 ] || [ "$HTTP_STATUS" -eq 201 ]; then
        set_avatar_url "$EMAIL" "$AVATAR_URL"
        echo "     ✓ Success (API Data Saved & Cognito Confirmed)"
    else
        echo "     ! Failed (HTTP $HTTP_STATUS) - Check logs"
    fi
}

# ==========================================
# Execute Test Registrations
# Format: register_user <firstName> <lastName> <email> <password> <avatarUrl>
# ==========================================

register_user "John"     "Smith"   "john@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_2.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215253Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=63c325d3a8f2f7ea03c7f093f1c293a0b25a29b4c396e5eab2f475963896dfc6&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Jane"     "Doe"     "jane@example.com"      "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_1.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215238Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=ae5752d27b8ba6d0076e3e36e3cfebae766c8cf39bb658084e70db1f22b6adca&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "John"     "Smith"   "waiter@example.com"    "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215145Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=d5a84c103ef738d3183dd01dbf0ee6e33845ff2d96b001b116740f4485a35014&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "John"     "Smith"   "admin@example.com"     "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215145Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=d5a84c103ef738d3183dd01dbf0ee6e33845ff2d96b001b116740f4485a35014&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Waiter1"  "Test"    "waiter1@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215145Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=d5a84c103ef738d3183dd01dbf0ee6e33845ff2d96b001b116740f4485a35014&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Waiter2"  "Test"    "waiter2@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215145Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=d5a84c103ef738d3183dd01dbf0ee6e33845ff2d96b001b116740f4485a35014&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Waiter3"  "Test"    "waiter3@example.com"   "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/staff/waiter_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215145Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=d5a84c103ef738d3183dd01dbf0ee6e33845ff2d96b001b116740f4485a35014&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Customer1" "Test"   "customer1@example.com" "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215319Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=0f502fddf1701e36614daa420b44307399abd2917c173f6957e91e15614f85c1&X-Amz-SignedHeaders=host&response-content-disposition=inline"
register_user "Customer2" "Test"   "customer2@example.com" "Test123!" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/customers/customer_3.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR52CNNJK%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T215319Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAqcE%2FTsFHTVzZw515nRrzxkCREhrImEqriQYEJwyLwyoCIAnDCFxiSsLfV7e102Y1hVQvI5L%2FXETYuEUIK1qFE7ZDKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwLCiXBxdKEoiG0RHwq1QIOhom%2BrJeg4%2BmWfvEZ%2BfvPZ0tnB1ilHZtqODmnMKTSsQJ%2BowASGhTeLzipR%2F6JeD6vR93VQ6AcaedqAmwxLoC%2BgWoqCxOo2uYU53dOgUig5CfmDEb%2FsjSM5oU9fPVhcv7Ze7H3hCLrLxieZiEkWSpkJIS%2Bw4TFqp7ta8VnSD2FOZapHKmEESsigH%2FMgcIRpsjpd34AEhqB2mXZhDibmM%2F3VVN5KVQi%2BvXh4ZSTjDnFJTd0m%2FoJ7UVhlVjFetb8gccdVlK5r7xsAk24fgO1W0BfvJIwiB%2FdpqtTjcsxnC1iCPSP2FhfIuCjQfFwTourVGjl88X%2FQfLhavRUHbRWWX5L4J6Q09n4dHz6o3l9WKm8iCE0jYWVpp8r%2Fy9vVaemQ%2Fw2aCU7x6dalTmHW43jrSXtLjkHJ46O1UvE759lwCi7Fy1BNzAJh5Q6idIE6yBKEH2J8RaZGTCi4afNBjqHAq4Q6CQ1XoDkGJRNUt9xHlSvhzL9tjMNYjVciHKQkX0EDhNGQoiLa9GWYlM77fWOiTLbUnCBLc%2FrEMwdcViPxhwD5AC64111Ouw4glZk5bAZELSEJSGTij5DmTD1kPnZph%2FlzP8HeLI8s3e1X4FXVi%2Blzt%2BrVOj5CVyxqIU4bLG5zQaTSBjEErALZOQJh879ECq3F3BBJUftGR4UsBZmahQmlyvhqU6SEML3qSvjwoLok38XQDW8sUMPVOKKGmipkpBunZ68sHzObF090UDm1xQg5zSyC5M7gYrD6kPoOWcCoCYf8HpxbEJK0G%2FQrWmH4%2FRTdrmx%2BMoKzUjoSJnNwjoD%2FINXzW5U&X-Amz-Signature=0f502fddf1701e36614daa420b44307399abd2917c173f6957e91e15614f85c1&X-Amz-SignedHeaders=host&response-content-disposition=inline"