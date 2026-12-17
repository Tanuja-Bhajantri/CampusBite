package com.campusbite.interfaces;

/**
 * Contract for users or orders eligible for campus discounts.
 *
 * <p>Demonstrates Module 2 {@code default} and {@code private} interface methods.
 */
public interface Discountable {

    double getDiscountRate();

    default double calculateDiscountAmount(double subtotal) {
        if (subtotal <= 0) {
            return 0.0;
        }
        double safeRate = clampRate(getDiscountRate());
        return Payable.roundCurrency(subtotal * safeRate);
    }

    default String getDiscountDescription() {
        int pct = (int) Math.round(clampRate(getDiscountRate()) * 100);
        return pct > 0 ? pct + "% Student Discount" : "No Discount";
    }

    private double clampRate(double rate) {
        if (rate < 0.0) {
            return 0.0;
        }
        return Math.min(rate, 0.50);
    }
}
