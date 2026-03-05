#!/bin/bash

echo "Starting Main Project Database Population..."

# ==========================================
# 2. Execute Child Scripts
# ==========================================

echo "--- Populating Staff Email List ---"
if [ -x "./seeders/fill-in-staff-email-list.sh" ]; then
    ./seeders/fill-in-staff-email-list.sh
else
    echo "  ! Error: fill-in-staff-email-list.sh not found or not executable."
fi

echo "--- Populating Locations ---"
if [ -x "./seeders/fill-in-locations.sh" ]; then
    ./seeders/fill-in-locations.sh
else
    echo "  ! Error: ./fill-in-locations.sh not found or not executable."
fi

echo "--- Populating Dishes ---"
if [ -x "./seeders/fill-in-menu.sh" ]; then
    ./seeders/fill-in-menu.sh
else
    echo "  ! Error: ./fill-in-menu.sh not found or not executable."
fi

echo "--- Populating Tables ---"
if [ -x "./seeders/fill-in-tables.sh" ]; then
    ./seeders/fill-in-tables.sh
else
    echo "  ! Error: ./fill-in-tables.sh not found or not executable."
fi

echo "--- Populating Feedbacks ---"
if [ -x "./seeders/fill-in-feedbacks.sh" ]; then
    ./seeders/fill-in-feedbacks.sh
else
    echo "  ! Error: ./fill-in-feedbacks.sh not found or not executable."
fi

echo "--- Populating Reservations ---"
if [ -x "./seeders/fill-in-reservations.sh" ]; then
    ./seeders/fill-in-reservations.sh
else
    echo "  ! Error: ./fill-in-reservations.sh not found or not executable."
fi

echo "--- Populating Orders ---"
if [ -x "./seeders/fill-in-orders.sh" ]; then
    ./seeders/fill-in-orders.sh
else
    echo "  ! Error: ./fill-in-orders.sh not found or not executable."
fi

echo "--- Registering Users ---"
if [ -x "./seeders/register-users.sh" ]; then
    ./seeders/register-users.sh
else
    echo "  ! Error: ./register-users.sh not found or not executable."
fi

echo "Database population complete!"