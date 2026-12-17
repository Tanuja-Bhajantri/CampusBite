package com.campusbite.interfaces;

import com.campusbite.config.AppConstants;

/**
 * Contract for objects that can be formatted as thermal canteen receipts.
 *
 * <p>Demonstrates Module 2 {@code default}, {@code static}, and {@code private} interface methods.
 */
public interface Printable {

    String formatForReceipt();

    default String getHeaderBanner() {
        return formatCenteredBanner(AppConstants.APP_NAME.toUpperCase() + " SMART CANTEEN");
    }

    default String getFooterLine(double grandTotal) {
        return formatCurrencyLine("GRAND TOTAL", grandTotal);
    }

    static String repeatDash(int count) {
        return "-".repeat(Math.max(1, count));
    }

    private String formatCenteredBanner(String title) {
        return repeatDash(44) + "\n   " + title + "\n" + repeatDash(44);
    }

    private String formatCurrencyLine(String label, double amount) {
        return String.format("%-26s %c%10.2f", label, AppConstants.CURRENCY_SYMBOL, amount);
    }
}
