package com.restaurantbackendapp.util;

public final class RestaurantConstants {

    private RestaurantConstants() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    public static final int MINUTES_IN_HOUR = 60;
    public static final int START_OF_WORK = 10 * MINUTES_IN_HOUR; // 10:00 (600 mins)
    public static final int END_OF_WORK = 22 * MINUTES_IN_HOUR;   // 22:00 (1320 mins)
    public static final int TIME_TO_EAT = 90;
    public static final int TIME_TO_CLEAN = 15;
}
