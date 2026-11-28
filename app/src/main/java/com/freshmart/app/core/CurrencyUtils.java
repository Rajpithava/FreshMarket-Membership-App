package com.freshmart.app.core;

import androidx.annotation.NonNull;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Indian Rupee (₹) currency formatter and GST calculation utilities.
 */
public final class CurrencyUtils {
    private static final Locale INDIA_LOCALE = new Locale("en", "IN");

    private CurrencyUtils() {}

    @NonNull
    public static String formatInr(double amount) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE);
        if (Math.abs(amount - Math.rint(amount)) < 0.005) {
            nf.setMaximumFractionDigits(0);
            nf.setMinimumFractionDigits(0);
        } else {
            nf.setMaximumFractionDigits(2);
            nf.setMinimumFractionDigits(2);
        }
        String formatted = nf.format(amount);
        return formatted.replace("INR", "₹").replace("Rs.", "₹").trim();
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static double calculateGst5Percent(double taxableAmount) {
        return round2(Math.max(0.0, taxableAmount) * 0.05);
    }
}
