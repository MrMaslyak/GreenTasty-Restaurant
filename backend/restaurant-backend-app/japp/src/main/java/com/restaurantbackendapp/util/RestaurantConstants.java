package com.restaurantbackendapp.util;

public final class RestaurantConstants {

    private RestaurantConstants() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    public static final int MINUTES_IN_HOUR = 60;
    public static final int WORK_START_HOUR = 10;
    public static final int WORK_END_HOUR = 22;
    public static final int START_OF_WORK_MIN = WORK_START_HOUR * MINUTES_IN_HOUR; // 10:00 (600 mins)
    public static final int END_OF_WORK_MIN = WORK_END_HOUR * MINUTES_IN_HOUR;   // 22:00 (1320 mins)
    public static final int TIME_TO_EAT_MIN = 90;
    public static final int TIME_TO_CLEAN_MIN = 15;
}
