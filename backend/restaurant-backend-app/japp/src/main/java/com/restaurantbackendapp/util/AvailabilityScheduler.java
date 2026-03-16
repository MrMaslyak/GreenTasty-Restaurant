package com.restaurantbackendapp.util;

import java.util.ArrayList;
import java.util.List;

import static com.restaurantbackendapp.util.RestaurantConstants.*;

/**
 * Generates a "Dynamic Grid" of available restaurant reservations.
 * Instead of forcing customers into fixed slots (e.g., exactly 12:00, 13:30),
 * this builds a maximized schedule anchored around the customer's requested time.
 */
public class AvailabilityScheduler {

    // Simple data carrier for time blocks
    public static class Interval implements Comparable<Interval> {
        private int start;
        private int end;

        public Interval(int start, int end) {
            this.start = start;
            this.end = end;
        }

        public int getStart() { return start; }
        public int getEnd() { return end; }

        @Override
        public String toString() {
            return String.format("%02d:%02d-%02d:%02d", start / 60, start % 60, end / 60, end % 60);
        }

        @Override
        public int compareTo(Interval other) {
            if (this.start != other.start) {
                return Integer.compare(this.start, other.start);
            }
            return Integer.compare(this.end, other.end);
        }
    }

    /**
     * Core algorithm: Evaluates a requested time against existing reservations,
     * handles overlaps by snapping to the next valid slot, and generates all
     * possible slots for the rest of the day.
     */
    public static List<Interval> getDynamicAvailableSlots(int reservationTime, List<Interval> takenSlots) {

        // 1. ADD SENTINELS (DUMMY RESERVATIONS)
        // We add artificial reservations at the start and end of the day.
        // This prevents IndexOutOfBounds exceptions when looping and forces the grid to stay within working hours.
        // We shift them by TIME_TO_CLEAN so the algorithm doesn't try to add cleaning time BEFORE opening or AFTER closing.
        takenSlots.add(0, new Interval(START_OF_WORK_MIN - TIME_TO_CLEAN_MIN, START_OF_WORK_MIN - TIME_TO_CLEAN_MIN));
        takenSlots.add(takenSlots.size(), new Interval(END_OF_WORK_MIN + TIME_TO_CLEAN_MIN, END_OF_WORK_MIN + TIME_TO_CLEAN_MIN));

        // 2. OUT-OF-BOUNDS FALLBACK
        // If the user requests a time before opening or too close to closing,
        // default the anchor to the start of the day to show them the full standard schedule.
        if (reservationTime < START_OF_WORK_MIN || reservationTime + TIME_TO_EAT_MIN > END_OF_WORK_MIN) {
            reservationTime = START_OF_WORK_MIN;
        }

        int i = 0; // Pointer for the takenSlots array
        int currentTime = reservationTime;

        // 3. FIND THE ANCHOR POINT
        // Walk through the existing reservations to figure out exactly where the requested time fits.
        while (i < takenSlots.size()) {
            if (currentTime >= takenSlots.get(i).getEnd() + 15) {
                // We are chronologically past this reservation. Keep searching forward.
                i++;
            } else if (currentTime < takenSlots.get(i).getStart()) {
                // We found an open space BEFORE this reservation. Break here; this is our insertion point.
                break;
            } else {
                // COLLISION! The requested time falls inside an existing reservation (or its cleaning time).
                // Snap the anchor forward to the end of this blocking reservation to maximize table usage.
                currentTime = takenSlots.get(i).getEnd() + 15;
                i++;
                break;
            }
        }

        // 4. BUILD TIMELINE FORWARD
        // From our found anchor point, generate all slots until the end of the day.
        List<Interval> availableSlotsAfterReservation = getAvailableTimeslotsAfterReservation(currentTime, takenSlots, i);

        // 5. ADJUST POINTER FOR BACKWARD BUILD
        // We need to know exactly where to start building the timeline backward.
        if (!availableSlotsAfterReservation.isEmpty() && availableSlotsAfterReservation.get(0).start == currentTime) {
            // The exact requested time was valid and booked. Step back one reservation to start checking for backward slots.
            i--;
        } else {
            // The requested time was NOT bookable (e.g., the gap was too small).
            // Anchor the backward build to the start of the blocking reservation.
            currentTime = takenSlots.get(i).getStart();
            i--;
        }

        // 6. BUILD TIMELINE BACKWARD
//        List<Interval> availableSlotsBeforeReservation = getAvailableTimeslotsBeforeReservation(currentTime, takenSlots, i);
        List<Interval> availableSlotsBeforeReservation = new ArrayList<>();


        // 7. MERGE, SORT, AND CLEANUP
        availableSlotsBeforeReservation.addAll(availableSlotsAfterReservation);
        availableSlotsBeforeReservation.sort(null);

        // Remove the dummy sentinels before returning so they don't corrupt the actual database state reference
        takenSlots.remove(0);
        takenSlots.remove(takenSlots.size() - 1);

        return availableSlotsBeforeReservation;
    }

    /**
     * Iterates forward through the day, squeezing in 90-minute blocks wherever they fit
     * before hitting the start of the next database reservation.
     */
    private static List<Interval> getAvailableTimeslotsAfterReservation(int currentTime, List<Interval> takenSlots, int i) {
        List<Interval> availableSlots = new ArrayList<>();

        while (currentTime + TIME_TO_EAT_MIN <= END_OF_WORK_MIN && i < takenSlots.size()) {
            // Check if a full meal + cleaning fits BEFORE the next taken reservation starts
            if (currentTime + TIME_TO_EAT_MIN + TIME_TO_CLEAN_MIN <= takenSlots.get(i).start) {
                availableSlots.add(new Interval(currentTime, currentTime + TIME_TO_EAT_MIN));
                // Move clock forward by the meal + cleaning time to check for the next consecutive slot
                currentTime += TIME_TO_EAT_MIN + TIME_TO_CLEAN_MIN;
            } else {
                // Doesn't fit! A reservation is in the way.
                // Jump the clock over the reservation and check the next gap.
                currentTime = takenSlots.get(i).end + TIME_TO_CLEAN_MIN;
                i++;
            }
        }
        return availableSlots;
    }

    /**
     * Iterates backward through the day from the anchor point, squeezing in blocks
     * before hitting the end of the previous database reservation.
     */
    private static List<Interval> getAvailableTimeslotsBeforeReservation(int currentTime, List<Interval> takenSlots, int i) {
        List<Interval> availableSlots = new ArrayList<>();

        while (currentTime - TIME_TO_EAT_MIN - TIME_TO_CLEAN_MIN >= START_OF_WORK_MIN && i >= 0) {

            // MATH EXPLANATION: `2 * TIME_TO_CLEAN`
            // We need 15 mins to clean the slot we are placing, AND we must respect the 15 mins
            // of cleaning time required by the taken slot before us.
            if (currentTime - TIME_TO_EAT_MIN - 2 * TIME_TO_CLEAN_MIN >= takenSlots.get(i).end) {
                // It fits! Add it to the list.
                availableSlots.add(new Interval(currentTime - TIME_TO_EAT_MIN - TIME_TO_CLEAN_MIN, currentTime - TIME_TO_CLEAN_MIN));

                // Shift the anchor backwards to the start of the slot we just created
                currentTime = availableSlots.get(availableSlots.size() - 1).start;
            } else {
                // Doesn't fit. Jump the anchor backwards over the blocking reservation.
                currentTime = takenSlots.get(i).start;
                i--;
            }
        }
        return availableSlots;
    }
}