package cn.drcomo.vtp.util;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Utility methods for time operations
 */
public final class TimeUtil {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
                    .withZone(ZoneId.systemDefault());

    private TimeUtil() {
        // Utility class
    }

    /**
     * Format a timestamp as a human-readable string
     * @param epochMs timestamp in milliseconds since epoch
     * @return formatted timestamp string
     */
    public static String formatTimestamp(long epochMs) {
        return TIMESTAMP_FORMATTER.format(Instant.ofEpochMilli(epochMs));
    }

    /**
     * Format a duration as a human-readable string
     * @param millis duration in milliseconds
     * @return formatted duration string (e.g., "1.234s", "123ms")
     */
    public static String formatDuration(long millis) {
        if (millis >= 1000) {
            return String.format("%.3fs", millis / 1000.0);
        }
        return millis + "ms";
    }

    /**
     * Get current timestamp in milliseconds
     * @return current time in milliseconds since epoch
     */
    public static long now() {
        return System.currentTimeMillis();
    }

    /**
     * Check if a timestamp is within a time window from now
     * @param timestampMs the timestamp to check
     * @param windowMs the allowed window in milliseconds
     * @return true if within window
     */
    public static boolean isWithinWindow(long timestampMs, long windowMs) {
        long now = System.currentTimeMillis();
        long diff = Math.abs(now - timestampMs);
        return diff <= windowMs;
    }

    /**
     * Calculate elapsed time from a start timestamp
     * @param startMs the start timestamp in milliseconds
     * @return elapsed time in milliseconds
     */
    public static long elapsed(long startMs) {
        return System.currentTimeMillis() - startMs;
    }
}
