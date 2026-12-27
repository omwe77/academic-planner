package com.academicplanner.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Date parsing and formatting helpers.
 * A single place for the accepted date format keeps validation messages consistent.
 */
public final class DateUtils {

    /** Format shown to the user everywhere: 2026-12-18. */
    public static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    /** How far in the past a due date may legitimately sit. */
    public static final int MAX_PAST_YEARS = 1;

    /** How far in the future a due date may legitimately sit. */
    public static final int MAX_FUTURE_YEARS = 5;

    private DateUtils() {
        // utility class
    }

    /**
     * Parses a user supplied date.
     *
     * @param text date in yyyy-MM-dd form
     * @return the parsed date
     * @throws DateTimeParseException when the text is empty or malformed
     */
    public static LocalDate parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new DateTimeParseException("Date is required.", String.valueOf(text), 0);
        }
        return LocalDate.parse(text.trim(), DISPLAY_FORMAT);
    }

    /** Formats a date for display, tolerating nulls. */
    public static String format(LocalDate date) {
        return date == null ? "" : date.format(DISPLAY_FORMAT);
    }

    /** True when the date sits within the accepted window around today. */
    public static boolean isWithinReasonableRange(LocalDate date) {
        LocalDate today = LocalDate.now();
        return !date.isBefore(today.minusYears(MAX_PAST_YEARS))
                && !date.isAfter(today.plusYears(MAX_FUTURE_YEARS));
    }

    /** Inclusive window used in the validation error message. */
    public static String reasonableRangeDescription() {
        LocalDate today = LocalDate.now();
        return format(today.minusYears(MAX_PAST_YEARS)) + " and " + format(today.plusYears(MAX_FUTURE_YEARS));
    }
}
