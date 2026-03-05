package com.restaurantbackendapp.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates a "Dynamic Grid" of available restaurant reservations.
 * Instead of forcing customers into fixed slots (e.g., exactly 12:00, 13:30),
 * this builds a maximized schedule anchored around the customer's requested time.
 */
public class AvailabilitySchedular {

    private static final int MINUTES_IN_HOUR = 60;
    private static final int START_OF_WORK = 10 * MINUTES_IN_HOUR; // 10:00 (600 mins)
    private static final int END_OF_WORK = 22 * MINUTES_IN_HOUR;   // 22:00 (1320 mins)
    private static final int TIME_TO_EAT = 90;
    private static final int TIME_TO_CLEAN = 15;

    // Simple data carrier for time blocks
    private static class Interval implements Comparable<Interval> {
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

    public static void main(String[] args) {
        System.out.println("=== DYNAMIC GRID TEST SUITE ===\n");

        // Existing reservations from the database
        List<Interval> takenSlots = new ArrayList<>();
        takenSlots.add(new Interval(840, 930));   // 14:00 - 15:30 (Lunch Rush)
        takenSlots.add(new Interval(1080, 1170)); // 18:00 - 19:30 (Dinner Rush)

        // ---------------------------------------------------------
        // SCENARIO 1: The "Perfect Fit"
        // Customer asks for a time in the middle of an open gap.
        // ---------------------------------------------------------
        System.out.println("1. Customer asks for 16:15 (Perfect fit)");
        System.out.println("   Database reserved : " + takenSlots);
        int req1 = 975; // 16:15
        List<Interval> slots1 = getDynamicAvailableSlots(req1, takenSlots);
        System.out.println("   Result          : " + slots1 + "\n");

        // ---------------------------------------------------------
        // SCENARIO 2: The "Direct Collision"
        // Customer asks for 18:15, which is right in the middle of
        // the existing 18:00-19:30 dinner reservation!
        // ---------------------------------------------------------
        System.out.println("2. Customer asks for 18:15 (Collides with 18:00 reservation)");
        System.out.println("   Database reserved : " + takenSlots);
        int req2 = 1095; // 18:15
        List<Interval> slots2 = getDynamicAvailableSlots(req2, takenSlots);
        System.out.println("   Result          : " + slots2 + "\n");

        // ---------------------------------------------------------
        // SCENARIO 3: The "Domino Cascade"
        // Customer asks for 13:00. The 90-min meal takes them to 14:30.
        // This crashes into the 14:00 reservation, forcing a shift.
        // ---------------------------------------------------------
        System.out.println("3. Customer asks for 13:00 (Meal overlaps next reservation)");
        System.out.println("   Database reserved : " + takenSlots);
        int req3 = 780; // 13:00
        List<Interval> slots3 = getDynamicAvailableSlots(req3, takenSlots);
        System.out.println("   Result          : " + slots3 + "\n");

        // ---------------------------------------------------------
        // SCENARIO 4: Too Late in the Day
        // Customer asks for 21:00. The 90 min meal would end at 22:30.
        // This violates the END_OF_WORK limit (22:00).
        // ---------------------------------------------------------
        System.out.println("4. Customer asks for 21:00 (Too close to closing time)");
        System.out.println("   Database reserved : " + takenSlots);
        int req4 = 1260; // 21:00
        List<Interval> slots4 = getDynamicAvailableSlots(req4, takenSlots);
        System.out.println("   Result          : " + (slots4.isEmpty() ? "[] (No valid slots possible)" : slots4) + "\n");

        // =========================================================
        // ADVANCED EDGE CASES
        // =========================================================
        System.out.println("=== ADVANCED EDGE CASES ===\n");

        List<Interval> tightSchedule = new ArrayList<>();
        tightSchedule.add(new Interval(720, 810)); // 12:00 - 13:30
        tightSchedule.add(new Interval(900, 990)); // 15:00 - 16:30
        tightSchedule.sort(null); // Ensure it is sorted before passing to algorithm

        // ---------------------------------------------------------
        // SCENARIO 5: The "Un-bookable Gap"
        // Customer asks for 14:00 (840).
        // There is a gap between 13:30 and 15:00, BUT with 15 mins
        // cleaning time on both sides, a 90 min meal physically cannot fit.
        // ---------------------------------------------------------
        System.out.println("5. Customer asks for 14:00 (Inside a gap that is too small)");
        System.out.println("   Database reserved : " + tightSchedule);
        int req5 = 840; // 14:00
        List<Interval> slots5 = getDynamicAvailableSlots(req5, tightSchedule);
        System.out.println("   Result          : " + slots5 + "\n");

        // ---------------------------------------------------------
        // SCENARIO 6: The "Perfect Start of Day"
        // Customer asks for 10:00 right when doors open.
        // We have a reservation at 11:45. A 90m meal + 15m clean is 105m.
        // 10:00 + 105m = 11:45. It should fit perfectly with zero wasted time.
        // ---------------------------------------------------------
        List<Interval> morningSchedule = new ArrayList<>();
        morningSchedule.add(new Interval(705, 795)); // 11:45 - 13:15
        morningSchedule.sort(null);

        System.out.println("6. Customer asks for 10:00 (Perfect fit against next reservation)");
        System.out.println("   Database reserved : " + morningSchedule);
        int req6 = 600; // 10:00
        List<Interval> slots6 = getDynamicAvailableSlots(req6, morningSchedule);
        System.out.println("   Result          : " + slots6 + "\n");

        // ---------------------------------------------------------
        // SCENARIO 7: Out of Bounds (Before Opening)
        // Customer tries to hack the system and book at 08:00 (480 mins).
        // ---------------------------------------------------------
        System.out.println("7. Customer asks for 08:00 (Before restaurant opens)");
        System.out.println("   Database reserved : " + tightSchedule);
        int req7 = 480; // 08:00
        List<Interval> slots7 = getDynamicAvailableSlots(req7, tightSchedule);
        System.out.println("   Result          : " + slots7 + "\n");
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
        takenSlots.add(0, new Interval(START_OF_WORK - TIME_TO_CLEAN, START_OF_WORK - TIME_TO_CLEAN));
        takenSlots.add(takenSlots.size(), new Interval(END_OF_WORK + TIME_TO_CLEAN, END_OF_WORK + TIME_TO_CLEAN));

        // 2. OUT-OF-BOUNDS FALLBACK
        // If the user requests a time before opening or too close to closing,
        // default the anchor to the start of the day to show them the full standard schedule.
        if (reservationTime < START_OF_WORK || reservationTime + TIME_TO_EAT > END_OF_WORK) {
            reservationTime = START_OF_WORK;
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
        List<Interval> availableSlotsBeforeReservation = getAvailableTimeslotsBeforeReservation(currentTime, takenSlots, i);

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

        while (currentTime + TIME_TO_EAT <= END_OF_WORK && i < takenSlots.size()) {
            // Check if a full meal + cleaning fits BEFORE the next taken reservation starts
            if (currentTime + TIME_TO_EAT + TIME_TO_CLEAN <= takenSlots.get(i).start) {
                availableSlots.add(new Interval(currentTime, currentTime + TIME_TO_EAT));
                // Move clock forward by the meal + cleaning time to check for the next consecutive slot
                currentTime += TIME_TO_EAT + TIME_TO_CLEAN;
            } else {
                // Doesn't fit! A reservation is in the way.
                // Jump the clock over the reservation and check the next gap.
                currentTime = takenSlots.get(i).end + TIME_TO_CLEAN;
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

        while (currentTime - TIME_TO_EAT - TIME_TO_CLEAN >= START_OF_WORK && i >= 0) {

            // MATH EXPLANATION: `2 * TIME_TO_CLEAN`
            // We need 15 mins to clean the slot we are placing, AND we must respect the 15 mins
            // of cleaning time required by the taken slot before us.
            if (currentTime - TIME_TO_EAT - 2 * TIME_TO_CLEAN >= takenSlots.get(i).end) {
                // It fits! Add it to the list.
                availableSlots.add(new Interval(currentTime - TIME_TO_EAT - TIME_TO_CLEAN, currentTime - TIME_TO_CLEAN));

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