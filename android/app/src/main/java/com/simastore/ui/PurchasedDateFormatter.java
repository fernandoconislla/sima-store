package com.simastore.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Display only the calendar date, derived from the backend purchased_at field. */
public final class PurchasedDateFormatter {
    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH);

    private PurchasedDateFormatter() {}

    public static String format(String purchasedAt) {
        if (purchasedAt == null || purchasedAt.trim().isEmpty()) return "";
        String input = purchasedAt.trim();
        // Accept ISO-8601 date or date-time from FastAPI without changing date due to timezone.
        if (input.length() >= 10) {
            try {
                return LocalDate.parse(input.substring(0, 10),
                        DateTimeFormatter.ISO_LOCAL_DATE).format(DISPLAY);
            } catch (DateTimeParseException ignored) {
                // Unknown format: show the backend-provided value rather than invent a date.
            }
        }
        return input;
    }
}
