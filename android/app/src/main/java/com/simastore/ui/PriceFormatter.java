package com.simastore.ui;

import java.util.Locale;

/** Display currency from the API, without silently swapping USD for PEN. */
public final class PriceFormatter {
    private PriceFormatter() {}
    public static String format(String currency, double amount) {
        String code = currency == null || currency.trim().isEmpty() ? "USD" : currency;
        return String.format(Locale.US, "%s %.2f", code, amount);
    }
}
