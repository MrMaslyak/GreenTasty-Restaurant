#!/bin/bash

# 1. Dynamically find and source the auth helper script
# This looks in the parent directory of wherever this script is located
source "$(dirname "$0")/../auth-helper.sh"

# If the auth helper failed, stop the script immediately
if [ $? -ne 0 ]; then
    echo "Aborting database insertion due to authentication failure."
    exit 1
fi

# Ensure this exactly matches the table name deployed by Syndicate
TABLE_NAME="dev-Locations"

echo "Adding locations to $TABLE_NAME..."

# Updated function to accept all required fields
add_location() {
    local LOCATION_ID=$1
    local ADDRESS=$2
    local DESCRIPTION=$3
    local TOTAL_CAPACITY=$4
    local AVERAGE_OCCUPANCY=$5
    local IMAGE_URL=$6
    local RATING=$7

    echo "  -> Adding $LOCATION_ID..."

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

    if [ $? -eq 0 ]; then
        echo "     ✓ Success"
    else
        echo "     ! Failed to add $LOCATION_ID"
    fi
}

# ==========================================
# Populate data exactly as defined in the Java List
# ==========================================

# Format: add_staff_member <email> <role> <locationId> <addedBy>
add_location "loc-001" "48 Rustaveli Avenue" "Located on bustling Rustaveli Avenue, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "10" "90" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_1.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLH4LPCQZXF%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T213558Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA0aCmV1LW5vcnRoLTEiRjBEAiBhG75DFPyQ2nhSCp65uGZmIt0tr5Eibg2wwHr1%2FEVdvQIgH3MYr0QCrBBD63I1n3WEe3qVK8yZwcslMrGF1mjCN2QqgQMI1%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FARAAGgw4NjQ4OTk4MzA0NzkiDM8NKDCdMPzghedfQCrVApwrNNYmhMYjp4eb0Kb6pfNoba4zbjOdIcMEutabZRzs%2FOFe9VD3nsMUcS%2BRmp7GGj5kmDjiPgrhfFOnN37ym9OPL8g4rdQN87cZm7Xgcx9HkQ%2B75gIn6EJsNF4mOODPkva5QNZmcP%2FZRvbFMKTs9bYEDuuLUhRW7T6uFhZZe6hr2yPvD8mzP2lgJtELyOT8yfU8ySKGvOyVxY3T5ufzUbTLFT2aDVMoVEFoZpvj%2BH%2BfPKum6M0zlOk44ZyZwpKYE%2FBzohjto%2BoIhTLkXC7qP4GrY0f6WkiLUq3YnwgJnr9sbITLK22R%2FiuXJ4vzjEN%2FEBli%2B0KJXX1ec9ImqMExL3%2F6tbWEs16aFKy1AsW%2BUMl%2FUFnGHsOuBPTsb9euY02YD1fsQGwL23NkGGQEcJHaGtV6VAhfm7qaTdxqoxgxZHBAFM%2FcV0s8ocA%2Fdf3jkDg%2BE72DlyzdMKLhp80GOogCnF25BjimTZF0XUZ7n%2BlLJmwFI765G0lbQA1WhxJp8NonkT%2F1QjAwztTHnRhK%2FiHiXKT6SBZPoHwTXuf1fC5XTsOO%2F8uAQDm3rxTtS1fbfUtrv%2BsGcy63hTysDBVKVxjBjvgMtJ7XkDess4ULTTA5Ej%2FdGnXsQLg1RoXTedDdaVmeYhl%2BAitfi8MIhnih7SkNqRz3HlkBkw9%2FfUk1IDVa4miOazj7XmON%2FWihtEVqrvitsPBcFy2pJdbI2%2BFnyRihKamnna%2B6D0g9eOZ10xnuG2E7hOON6Ll32h6sX%2BTjKapPEU%2B66ZLorlfHn2PfYLTKV5Gb%2FAGV8LKuG%2FP48JgWD2Rh7ufGzccg&X-Amz-Signature=1128f896a2cdfa2c74fde22099a75640ed2ca9a1965c5ffbce9d819211a4d149&X-Amz-SignedHeaders=host&response-content-disposition=inline" "4.73"
add_location "loc-002" "14 Baratashvili Street" "Located on bustling Baratashvili Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "16" "78" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_2.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLHQPA7YBLB%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T213621Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA0aCmV1LW5vcnRoLTEiRzBFAiEAqsUkmmc8yFjQKU%2BcqoY%2BiJBf4PjaysHIMCN6xl8oEfMCIBVBLE7qMXRDTZlNdlhREWfJY92X3OAT5PQNjT5Pvc%2FwKoEDCNf%2F%2F%2F%2F%2F%2F%2F%2F%2F%2FwEQABoMODY0ODk5ODMwNDc5IgzL1BtyNNSH9NMWdMQq1QICTteyZGB7HvpUHYk1hMiEW%2FJLWgXc3%2BIsoB0xNhFSVeMMIhvpEErC0q84hZfQjg0Zz1yOqemLcaMof%2FsZeWPqeYndYjtGRp1bMX4%2FS1jevSUaU6UTPkIpC2JHbRCC9gS%2BORbQrGr3V2O3mBhYKZP5OWeIhxgoQNDHm4QZlZfVkFHY88%2Ba%2F75FiQnfHWuJ3G2GyuXloYWmCd5vGDrOCM3eA68bFrdL7%2FBuEpMAwq3Hhmq560lLI5lphiQePxAxcdsSyZ7sDRZXnlczj87sab9%2BLHobEYCRLgKrj3poW1u4AJHz%2FMIdh5uHOr4IPNUxIIU7vTwOxoc9tYIbZbhQ7Lz5L53nXPKH5pWqEPQTDaTOv8Ddllt3AtYDGXmzKQCdezzSnLlSsY%2BR8qrbNBvzJ0CZU%2F6SD0sh2DAd2lbBQWNKqc%2FkXktlV8qDkLP7x3porLKOuAXJ%2FzCi4afNBjqHAq95iWemKorOJmCC1GYUwSCE5EUaAFUXAMA9QhUFf%2B8qSUPgsY8NH%2BPS2nc6LfbqhuDj23FSuix0GVheMNC7m1kPdkaGNf0tEqvpOB9TaF1VmaYDF4r%2BmD0JMzvIY3MiXyG8WjIVJzS8pRj6m%2FRH2PKWcckytYiyknccPSiec3gu6o8fJISy9%2BDHq5bvWycRfnC%2BXZqNMUlws0euwFvpAQKUGpFleGtJYHUf3UkcqBKJdvokFSFDJU94v0N9nw9k0legJHkVVxmfqZ8lp74YkRJijg8bT7I0JwgGRIsDdgsC3grTBM8tLdo%2B1wRoZ7BO66x5f3nn9D3SVR6c%2BzNLMsBGOWZ2eevX&X-Amz-Signature=23a8aa47a75c0bfd6a80cc46bdfe6f0d893ea705a1c949fb5aca82658b88e09c&X-Amz-SignedHeaders=host&response-content-disposition=inline" "4.73"
add_location "loc-003" "9 Abashidze Street" "Located on bustling Abashidze Street, this branch offers a perfect mix of city energy and a cozy atmosphere. Known for our fresh, locally sourced dishes, we focus on health and sustainability, featuring Georgian cuisine with a modern twist. The menu includes vegetarian and vegan options, along with exclusive seasonal specials. With its spacious outdoor terrace, this location is ideal for both casual lunches and intimate dinners." "20" "99" "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/locations/location_3.jpg?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Content-Sha256=UNSIGNED-PAYLOAD&X-Amz-Credential=ASIA4SYAMCLH5BUJFZTE%2F20260305%2Feu-north-1%2Fs3%2Faws4_request&X-Amz-Date=20260305T213624Z&X-Amz-Expires=300&X-Amz-Security-Token=IQoJb3JpZ2luX2VjEA0aCmV1LW5vcnRoLTEiSDBGAiEA2Lzmu6%2F3dQ%2FDfF0UFNGyYQkcgHdphDWxCCZNWBqGO%2FoCIQCE9gRKPAPppPJD9QBm74Cjs4JdNGa0xZrEIDvCzsTA%2FSqBAwjX%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F8BEAAaDDg2NDg5OTgzMDQ3OSIMmKEdCe8YY6MD0bcMKtUC3FHXXYen4ZoVWTIf6WxHfH%2BgqMNW6wwBvOBoNlBNCay2%2Bm%2B6UUqMcB3%2BASndwIF9a7a%2Fjy1jkh8ugpkwoVGcGYrWpKhgb%2FeHUPBcAiWr4G30DPbJnYfiCMakCZqsj1QLhsFIO3E6OiNJVkTc8eoTKWELqv2BuAd8HPhOc%2FkdTfmUzsl8DOQ69ZHlfnkL96xZjcNPFSsD%2FyqKgQl50Vkj28%2B8rROyfI63W7LGWCs4ThHhMhAsHu8oOPm58SRO3vrto%2F1awncbBikap7pxpPqQoo%2BuhIkNsNYDC6KMni7ptVy50aCMU5%2BKkxAbkjLPD6sCd%2Ft29sPx9%2BACnaDkPsp%2FIDbPGhyNit1I4LqeQPM23luIjfY7ae0x%2BfSeSIPBdpKMcDe%2BaQHu8IFrDM%2FP1%2F51619rD%2FpwLm%2FMlHd%2BMRS5A4hVLe20L9xNw9gLhw%2Bvn%2F%2FsyL%2Fw%2Bm8wouGnzQY6hgK320fMB7vE8ul5Ib6P38kdFy8xkh8onaR3DJJijV9nA7Nv31aqkOc0iivRoMrCjPucCS%2FqxPOTOGCXuvM2w270O1X%2BMqb0fU1qvKVlFdqRKpwq0HXcFpBQ4RKJnc822e48QE0Nnb3aLHlBntb6OJXGDP4xIVoJjcPJMWvid7QWg4JS5N66FwEIGtz2tvRwraqet83SnBnP8SDYRcEvSkuUYe7qXHasQ8Ys1fW4XxAIB9LXwiKvzipT6%2BkPQccTugHvI1xO8CrERUanXY9fFVxc4RkYjd%2B4enepJJOtwqksWh%2ByySvrrUH54VhF7qb5Pwd%2Bkfvg7nVdVw1isP40sRPgv4hS1Lx1&X-Amz-Signature=27e10549dc4c64fc33f42220c8d154407f914f97f9ae807ea2ec2d5ceb3cc718&X-Amz-SignedHeaders=host&response-content-disposition=inline" "4.73"

# Add any additional test cases below...