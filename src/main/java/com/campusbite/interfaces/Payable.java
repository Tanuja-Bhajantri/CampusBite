package com.campusbite.interfaces;

import com.campusbite.config.AppConstants;

/**
 * Billing contract for payable entities such as {@code Order}.
 *
 * <p>Demonstrates Module 2 concepts: interfaces, {@code default} interface methods,
 * {@code static} interface methods, and {@code private} interface helper methods.
 */
public interface Payable {

    double calculateSubtotal();

    double calculateGrandTotal();

    /**
     * Default GST calculation using {@link AppConstants#GST_RATE}.
     */
    default double calculateTax(double subtotal) {
        double valid = ensureNonNegative(subtotal);
        return roundCurrency(valid * AppConstants.GST_RATE);
    }

    /**
     * Static interface helper to round currency amounts to 2 decimal places.
     */
    static double roundCurrency(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }

    /**
     * Private interface helper shared by default billing methods.
     */
    private double ensureNonNegative(double amount) {
        return Math.max(0.0, amount);
    }
}
