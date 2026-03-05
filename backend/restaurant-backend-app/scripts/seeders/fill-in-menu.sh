#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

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
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_1.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHYL67YTFZ%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214308Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAhR3RRy4BytB1TQ93wktx9hlUupVaUUx9mw0AOEYr%2FIUCIH%2BBSmziBSWDhnGRBsAEcEnVygmPLwGiTXzevLPkxbsBKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgzKv7om6NWiPtbX6XYq1QItEAThaqOX8DlQ2Gx7jqzFLXVldTZQvmWgX7VwWBTFIlEaEr4y0J4%2BjYOmveKZzrdtwTu1em8qy%2F7JRK7WsOXKVaIDqbk9HB1orHpGLNioofQAJIxSzld%2BfbOEGBQpANqS1CXUawDYorYY%2BLiqu3YCPphpjw8YryX7ME6TlsFDSgHkQTjJ%2FC9o2uYjFCABHsEKiR0ZGYgFezrdibO5UDoJepVxtRx4%2BgVSHsHAhYJrkLjkDekr8gIYhpY0CW7mDV07p8PRPa6UvyPrkBFXShUDeSCMwS2EJkoEwLZyDQqGzYtjOMTCF%2Fwzygr0P6ZDbVT7q11i8FEkU0%2FAgYLU%2BNCCLIAuNJ8tS3Ogjez7jq49xDzWXdgWdT9QiaCRnOpwQsGEnU%2BZ4Eh46qwjZptIqt%2Bu69iC%2Bn8Fh%2BuT%2BU9N5mSJBhkBg46unz12Yg4GTeVQmHMQtclOAjCi4afNBjqHAidYlflxhEpUDt2pcgYkBCCQJxc1%2FDhUpyAJzmZ5xE2SrAZfFVUwcKiGCh%2BqGyKX2Pr8dG2CCivWErBdfXSgPGc81Hs2M%2BJmmEHBeJu%2Fsop89dN1fEKjyD%2F%2FIl1bOWVMNj7fUfY0A8q242sSLJ2iC1qxBhhvev6Y1q3PaqLtxlUnfadW20JEMcqFimhImYh5uYdSwMJzpizJZMjIYRKDLoQHLH9fG%2BZmoENBU2FqkoIqp6EJDQdFMUVuo6pDah8tQn21jeT8S4DEw8oarX8hx0V4uSWaHmik54rLRNRa8ye2BjU9MBCtWl5SYriMhnlur0D9kz4iU4eckw%2FWXH2Q7ATutVeN5lBr&X-Amz-Signature=5d774fc983cbe155784d3b23f9528459d9b26c58187d7c5714bfc1c5c5862ad6&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-002" "Grilled Salmon" "MAIN_COURSE" "28" "430" true \
  '{"S": "salmon"}, {"S": "lemon"}, {"S": "herbs"}, {"S": "garlic butter"}' "42" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLH2MXLG2KP%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214324Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEAllQFZFl7C%2F1T43IxLH9x9W0dLZfwDFnzg1jJeJK42BICIEn4toLDQQ%2FIHbM0QO%2FvSIq1d3jRrgHE2ipuUcticHZ9KoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgwGguw3v2TbDclU7xsq1QIaQUk%2FrI%2FAnSNns7UzAeiBliOVFYVTzC3fpCEe%2BMaim6kEvdrsjQtQTTPLg5RuXx75qYSotBtvVHOrztzwjBlU8O2Onxmpsn1LIWWV2uodZpnhtwO2GV2qxNeEkO96CxxKxY1FBp3NqcmZskMrZOJHCjV7CtDSPdwe1IuKTSVZEh4BEQ3aIpdURpX%2F16rO%2FdUCbTBlc3ANqk%2BZr2QS7yqFEQEihtirQrgXJSbc98AAGB68PR1rY8fnIOFIqGKWiosgj02bCB0SsXLC29FWWvEIjWTEL4Dq8MwVNyNKi38cISTTjZko9vH1PRC3gu8gcENVQaU9%2FUrCdj%2B2JJUm90hjF7sS9Chmcvyx7raJrKsMTD0WXhA7SZXOiZRSVVvnrw6tSsd%2Bk%2FLonIMvs3TYNG7%2BXJ16qXKZ34x%2FkiYeU6ZGS%2Fnq7QxznlyC3tXTRQdBTyef0ou%2BBDCi4afNBjqHAgq5z7io%2BFEM1hm%2FQCwDqUpJqGdUyVPz9kwIo1iTY2V2wttVWfWK%2BUsQY1vbSY7EzqQCdagnE%2BTyEhiQqXH7Djue%2B%2B%2FOtOkFezE760%2B8X7Dr8OPJJ65CJTqApJ%2FsSYopqqy3XGiedFHiOEFCUahUti2OPVgAJYwnniB3DKbKp3gmKTMirifNcI87xnG90vqmQkCn1oQuLOfe8drx1ZhnGw1qtDV%2F6jv4FEVWPhDA84pi5OoSnnO7Q9mvys0tN9K%2Brfo4z7Ykd239TEAxhUQFNGvKRlQTew5gMbRq5MvSZu5KhH8TcpzTTJAIy3G%2FFvI%2FMjSZR%2F8FmiBwZ0csahgmdhSYiig0%2BhCJ&X-Amz-Signature=15bda1394091f3c3dd4c6ad148ab2f338007e4e84069e34339bbd67f7cb105b0&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-003" "Chocolate Lava Cake" "DESSERT" "9" "430" false \
  '{"S": "chocolate"}, {"S": "butter"}, {"S": "eggs"}, {"S": "flour"}' "18" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_3.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHSL6MJDQ3%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214344Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiBBWAf6kk%2BzJQRHanwdC%2FMZ5%2FfR%2BEVvcI0ADJUZK%2BZU%2FgIhALW%2F4IUZPCAUyqoMRdUO568wGcGy30agYmrdIMQh54bQKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgxAeu72lWfA39kH2koq1QKQmuSTqbnv8MJfJfikphZWInqs%2BLBbZv0AncrNIASFNKGoOU6wbPBnjQuuqWFgSLebG0763I0DCqpsS%2FZ7DjMSn9LGZuNVOddOYLqg8gub1fyVnijOkE24d8zA0Qa855vRpbAgkqAFeK6umnCYucSxFwspTu4%2BHsr2SyGFs%2BBFx4z4KDGXHGDPCV%2FmZsVrLQ1fPc21wfUVNGx1OJu%2FLC7m84Q%2FcpxH3%2FVhbG2VgOSxWEZESrJwcj8qc2ev0v1Q4KZFZVhvrrRL1%2Fo%2FSYS1YWkRoN1TK8qVMM5P08Pn0SVCDjrMtSr6fhahh%2BgAlUzzXaib%2FK2lbmYBmw87BDxTZbDbsu0qUXUio9dRt0aB%2BKloJ7EjjutZ22w2x1x06357CKbS%2B0lQ0WhI4cgjHkdkgK9vCz36VHDV5lmQA2usHNO%2B6wxZibzMkKiLYcSpJyd3X4HhLTXClTCi4afNBjqHAoyBw9YQj1YrDHZP0pGbEVBxWczhp6k4XkrwC7c3mGfKzIwfEx6MvDj63oe6k5a5sou8t8gmurPFfxGIFRqNeGd1XODHPRHiJthrVMSs80P49sz0fjJtKtGUCtLUITkfISyMaPibhBJQ%2FDhYZmR7hnRAsKNUWP1rFygG5AUytopbGa4%2BRcNuYkQIkiweq%2BG6tf6sCmOIXBTYSBHt4StVgj04cj0XZDeNLtdG54rcVyL9PcyrUVmA3u3%2BO6uAWo4%2F47YmCMDfGfO%2F%2Fal8SHA5ylQTkbiCNzZG3ZPlQW11irIjS2h7Q6GurtG9j8f5QZbk9W5bCbMizQ%2FeB8yrjMH8P8fI7HqWIegx&X-Amz-Signature=68fdb33357bd24e589c14c35f33353c775952163a6222b1d5958fa81a4d6db94&X-Amz-SignedHeaders=host&response-content-disposition=inline"

# Non-popular dishes (orderCount < 10)
add_menu_item "dish-004" "Caesar Salad" "APPETIZER" "11" "320" true \
  '{"S": "romaine"}, {"S": "parmesan"}, {"S": "croutons"}, {"S": "caesar dressing"}' "5" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_4.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHSFS726KZ%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214408Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiSDBGAiEAocGpfJ1JpwHK6PzKY3HNo7s0BRflifJHaWqQiC%2FuV6YCIQD5JBpTEHRq6ZnSKonbw7XO%2FAFPViWdPholWR6fByD%2BLyqBAwjX%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F8BEAAaDDg2NDg5OTgzMDQ3OSIMHzv5Lvnfc1yQubw1KtUCr8LruTwIaeDA1AlZOqAaqqrWqbKIcaAXqVljzMcQYEZFVzbJoGsYvF2lIdueGgiwLgZH7vtgM5bARp%2Fu%2BywVy3R01QwrQ9x5CIbgNslYsxe%2FqxGs0goqL49lPI7Tt1kaQQboO2itfUr6byuJAjko4GAxIM3tRYpbZe4v4U8JFRuVkxH6JyVXbw6vJ%2FcoEgBTv3hhifPvl1nW1KUopsdZvgslYzQXUHqmTvEFsRwKb66r8Y3gsiLaBjF0LDKeB%2FgDYTK2UsA75YhcgFPGS2j%2BuYXOMkwtXIGcI%2BepOQy07PukZY4vZGzSimHoWcgHO7sLdN7tn38R%2FZLIjiGWfFNoH0YjRITQAoBpRwikksNwpabbZhVPtgYC8b2xbjTiMMFsJJ%2FjR4Vaz4KY60mey9VzZ4UIpYMnt4tMKtxq7aY6I0cRFZbjsA%2BPO5i0J9U5TMGoU6Fpcx0wouGnzQY6hgLR%2BNlVxlmGk%2BMPLjvzTuS9fe55PhcXVdjwRJkkBXRmqp0OKXa3xM1oGkZJfcrM0azLiYfb6f3nXTz%2FeocKExVKwMYRUmo649MwwITzEkUw8Kj%2Fkr%2B62qBLZ8Yi0S%2Fn%2BOg6XfVksg3hOg7zoGmiUoNdL17Z1HelONi17I1thVAcl4v8pUG5X7FbStwJitVTyFbV9%2BqKl6%2B48KsHWyh%2F4LTGYGtbbNxc%2FWUdC%2BT%2FR2JmVAstoDbE8C5q4OQBKc3%2BQYntu841tOkVYyW%2FPcjiHN%2BXkzno787QEkVmi8Ea71FfbW7B6CkX3nuLByXuLIHTR89XlPAOK%2BVk%2BmwlWbc8mW8t5S5OGoqK&X-Amz-Signature=c266792030721342d6d3da6d496b755d1836906afbf0fd1c00690e14fe0a77d4&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-005" "Beef Steak" "MAIN_COURSE" "35" "500" true \
  '{"S": "beef"}, {"S": "salt"}, {"S": "pepper"}, {"S": "rosemary"}' "3" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_5.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHR2K7BT6Y%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214420Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiB%2FJV6cOIU8vVh6zYlxNjVTlbhEQ3cVzAiQ24ThcU7QBQIhAJtd8prPaNVThW4zJcNBFP%2Ban7yhhs%2BmUv5QiJYtH2nlKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgzteeeKlS9%2BQ3kmPhsq1QLxhsWv8U6mByr8DojNtGvhL0I2NsHdwF5mfh3pf4wAWq1YdPj2cHbM%2FPlQ2Fm%2FTJWOr0Dvgk9LOZet%2BLo%2BMMIzFynOsNEuCiUTWuea4EBNjQevxOXx7uYWPTjeAATDUBqDRPPiCpIbs182oc%2FhdcwE0mjuJTfDtGOi%2FNsxNnC%2FeyCNt5VRkDJwb0jWZ%2FNN54w6h18UhKKjRlD0qqiTyb%2B6t%2BUH3i0EbNmRqejuvL75MptYEQxSfDEjM0r1%2BU7wN%2FnuSKumwlfq7s1qEC6eVUQ57EroHeGN5Q%2BzG86pfHzT%2FUawuTg2hc%2BKpUGYFmzu2z8I7Sym%2FFIwz4dPGn0T%2BXzjpjyPI9IQ7vFux1Ss8xGViNEFLYn8sItorYzOgBZmHBgGu3WteoV8lTIjlN1qttu13%2BNul%2FkW541c%2BrhdBDQeERDRDbtZaAKsyxWF0wNtL49s%2BZ5f7DCi4afNBjqHAoXydw91psgrl4jpsflbH%2BS24VhHqZc7KDJMyB%2F3AkIGBUEGb1aKGzoLvFUcc99oV7lNBr%2BzolE7xL7C3qEb%2F2gG4qFaTT4t678r5Pre2KaVTOqe5E680YzI5L5V7jOZpLFZ6AQ6DHm1QhKh5pBBgcfO8bAzbmrhRg6AtSzRYQAaB6cFqQXAmqvN68fa%2F6ih0R7UUbkT1g3mPPPNU7YBIbTvqTjx3RWCZjuvr1Zg8WOUCOYtqkpmcvKxGKBZmGkFDWJGnAjIgj4TDMbMZ9Q7MvlWtV1gs7mUhspMDohaa3l7afaPzXUbOm6c7Hr89N07dj263G7Dpxplzyn3Cva6PC4zj6cVZPFQ&X-Amz-Signature=490fec41dab0d09bed525a0414769ee703df2ea1444580e72873032bf6915819&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-006" "Tiramisu" "DESSERT" "8" "200" true \
  '{"S": "mascarpone"}, {"S": "espresso"}, {"S": "ladyfingers"}, {"S": "cocoa"}' "7" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_6.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHRXBPSKNO%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214432Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiBTqh%2FX1k8rQuxiBvcHh0Q%2B%2B0OI6I9ypGNL05j43FzE9gIhANabP7d07p%2BYZ5x60C3l0L1%2FOqcw6MNkDGd752F7wtqsKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgzkDklPqR%2FJfBerVyAq1QJTmwtk8dAM3JTsgcRvb8nnBx5KIk03809gXxHv8i7y2HRg1mGBMZqjZb5ciKuZfbitl4ET7y6bm1HVdklLhuGNcIXbWB5tj0ctPwDM8E4yQ8etxnc4QKOqjWBYU5pJzzVfnN0D6vyez5og%2FsAVBDL8DRi7wCJcETNLVK8yrXdms%2FHSd0RO%2F%2BLdyfdteKPRllHcGZU50m%2FnlSIZ4UOcdHwtcAxivxLOwOnKqej0k3HBNYl4miFRmORJw2%2FcK9seBHq7DqWQ4i589Eob7FZXtEOJkD78Yihz%2FieYvI2P%2BZ9Gf6Cwpr4x%2FXpG91iTd09rBqEiBybZzFcnOlj5srH6HvB7k4VmWbX%2F1G6ieWDYAjz2DQ7GQNQ%2Bh8X%2FG7F8eKI26ZZR5iBIqIWkBxzKR4JVMxJ8uvXlUGJ0FYBfNaCo%2Boa6k%2FOsuAALAZNJnEu%2BIyhaYuw7%2B0feFDCi4afNBjqHAhCkUvQcmhBT0apg1jqZVb9hokyAsT%2Fe1fLuI%2BjCrQnbQ2kHYYwvsf6BQNK91lEH%2BFGK%2BHJbcgayk0Sncdoeym5EvIet0tv5tWHU6tzeMQ0G%2FgfQBGy83kj0G%2BD8BABnp%2Fv4L15QSG1EDzRVPxNnIEvnAEbO7MiBOrmsb6CZtDztc798lmIVPez9sG6O8c7lsCHZUzfmmibGJQ5HtIT0i%2BgneBFIbFh4hSZCbHwt1YMm%2Fiarul1RmsnGeJc6pxD4VPWYCgtFjDwx2cvs1DB3r2GsixkrQKEq13QhUwTWcYDkEpbT%2BWCV2k4wn35HcJbRro8rnrxwYUsBqB16nZmZYGUwif0ckg0a&X-Amz-Signature=36199f8b7d7f94c3ff8118b7cf9749dbbac3676c1cf6dbfee7400d4859254984&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-007" "Bruschetta with Tomato & Basil" "APPETIZER" "10" "180" true \
  '{"S": "baguette"}, {"S": "tomato"}, {"S": "basil"}, {"S": "garlic"}, {"S": "olive oil"}' "31" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHVDGUPEB2%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214446Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiRzBFAiEA7SWr6jJxFTSUjl7lx%2F%2BTtDYTCrtbeu0Wp9xvF5mLAccCIGGjEnmobUbKra4S43Lfwyd6SyBoW%2BCo2mf4ioAzfLqtKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgxihL5hQJniP1ep%2BHsq1QLq3CULP0H99egHXurQidPMpU1RASM%2FSUUNuWbibqBNDRTZcBom3jo6IGriF%2BGvVeVVeScCqG7ICzddT5VTwjjeKnH0rXGbXTe75ZI7T7BnT%2Frka%2Fc3QOeF72xOe%2FFK4s8bQaW83Tlp6Q%2FBUjVkH3WrDCXROwoa727cY2kqBXVsRpOQjmwOlf8Jut3u84wZMsjampEm71u2%2FtQTFuXaDt4I45TYvBcMzgfEUT7ZnSkG26ioYCpE%2BA2kL2QuWuNvubt4OiTfSvCLoj2L5ZvowGjqRok4YNOBqykj%2BxUUCkQNlpj%2Fwo0SEjuIGz2D5vxJHzmvxeL9bY7eWToN45MJ%2FyH7mSH4pBIJI2k5B1GvSuBTr1uD0kn50CR46v2nH0becqlgCNJuIwMoDmWLDw1fyvu8WWP5T26fZEL55qztIn4ftDrqpp7JliyZinUMPV5FOnlsRQHmfzCi4afNBjqHApbqZToJuBhnM1dJkKeXc5AdJDhJMoD0V7oft6a7tyX6rmp7F74YIAd1U80euFrLFybZ5hdTr%2F%2BpLEtKTH%2Bp%2Fc8whQnNXSbb9XkSv4gXOXlHLc%2B%2B9p04DbzCtSB8U2Lq8VtZeJZKjGHvn2DdBZmvA6HnjATGJVaReTIoS0dQwDJUWFY8lEKUHCZZg%2FW4fBjBgQC70OdeeVExA6CsKMKLN229aE8xBtjjZCxESnU%2FeCvk9GAK%2Faoi06EaqQA9bn%2FhLqAdmCXtuL2SwnJIx%2B7a3ILtYD2C1RoUdaH666blH7Ijr8oWCiCprGey6AT50B7yOQnakeRBgDznV%2FtzWoTSr%2BPA5chp2AKM&X-Amz-Signature=977a4035296ca9f16d172115b81d90a9100c18017eace548d0f41b9a5726949b&X-Amz-SignedHeaders=host&response-content-disposition=inline"

add_menu_item "dish-008" "Crème Brûlée" "DESSERT" "8" "150" true \
  '{"S": "cream"}, {"S": "egg yolks"}, {"S": "sugar"}, {"S": "vanilla"}' "22" \
  "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_8.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHYQSGQ2TY%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T214502Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA4aCmV1LW5vcnRoLTEiSDBGAiEAwCSiYOB2jRXesfL9mMxdKHEBO%2FC%2Fkm1zXVUuaCsveZMCIQDCjfu7Q7K%2BY2cYgy9cnVGFRcALLEO1Z%2FHFVKfqLkB8MSqBAwjX%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F8BEAAaDDg2NDg5OTgzMDQ3OSIMhsGEgz%2BtXT5gT6GGKtUC7h5DNULg1l9jSPQJmQY9PRJwHOCR0sZN7pmQlb%2FQGKGdqLERnA9XinWLErlxN02O1uSTyrzX8Mt6qsW6kM6X6X4HyECC%2FymmlqKGC1ivg%2BNVqXNhQXIgJGFHP%2BV5nsurDUxeiK7qkoi2GPM5Zw8U2QLfBgPl2JYHzLP1wOipTMfFeWUNqkcHJeZ3WeaNfSXHrqX8%2F7W%2B5uPCh3nksjTUzCzINCdqk1lquwmF4VsYkif4jTgZKC7VE3%2BUIDmgSExHYp4vCvP7HGDR8clWOnb2nhuMZ36tpNVQPHp%2F9DRW4CqkD7h97Bn4utzObEOxO%2BKMMB5hyTuzjj4nyoorcaq4gYp2QrXctbvCyknuJynwZCREKteSp%2F2ZaNrf%2BSrKEwofYe%2B3I2WlqfhPRQSvbhafvu9iRntYmBOCzrnefZzADVI21f22DOQ43eYd7DDz4MmRZINK4nYwouGnzQY6hgIfBkdsurDSjWPw5GS5smLtGvKwkMZRnmY4V8O2biPJ1lSlY%2F01NWiHIJaBmYSt1kKdm2zWKOUWYXoZvmDGNEy6B4f%2FGpnOYMJEOVDyJU0p%2Fe%2BubYU8zwYRnQCnJ52qNSW75QWT6TmhU0VGILDmM0%2FVP5Lms1jvB3Ci5QBoU2MpXrBEkRT1PbEJIh1Id4a%2BVLDWz%2FnH7ZRJHOMYwbT2ZPCwEyQjomSGuHPZU1mDyjJ%2BsdnEJ%2BvP%2B91Fn7dM6ssTrn5gu1Azu4OzsXERImQ8GP38cLM0LgZnTcD7MVIDcDG5i31wjvdnA%2Bot244s%2FiTdOEGF9aKCYCBTX%2BG7dvdJ4Fe7DaIoBI7h&X-Amz-Signature=e2c8cbd186338dac1eba2fe58fcbc926f5d56359a4ccc9145323e7fc9158919d&X-Amz-SignedHeaders=host&response-content-disposition=inline"

echo ""
echo "Done! Popular dishes (orderCount >= 10): dish-001, dish-002, dish-003"
echo "Non-popular dishes (orderCount < 10): dish-004, dish-005, dish-006"