package com.crave;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Determines the current time and maps any time of day to a meal period:
 *   - Morning   : 05:00 to 11:59
 *   - Afternoon : 12:00 to 17:59
 *   - Night     : 18:00 to 04:59
 */
public class MealPeriodUtil {

    private static final DateTimeFormatter INPUT_FORMAT = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    /**
     * Fetches the current system time using Java's LocalTime API.
     */
    public static LocalTime getCurrentTime() {
        return LocalTime.now();
    }

    /**
     * Returns "Morning", "Afternoon", or "Night" for the given LocalTime.
     */
    public static String getMealPeriod(LocalTime time) {
        int hour = time.getHour();
        if (hour >= 5 && hour < 12) {
            return "Morning";
        } else if (hour >= 12 && hour < 18) {
            return "Afternoon";
        } else {
            return "Night";
        }
    }

    /**
     * Parses a user-entered 24-hour time string such as "09:30" or "21:15".
     * Returns null if the format is invalid.
     */
    public static LocalTime parseCustomTime(String input) {
        if (input == null) {
            return null;
        }
        try {
            return LocalTime.parse(input.trim(), INPUT_FORMAT);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * Formats a LocalTime into a readable 12-hour clock string (e.g., "09:30 AM").
     */
    public static String formatTime(LocalTime time) {
        return time.format(DISPLAY_FORMAT);
    }
}
