package com.campusbite.service.payment;

import com.campusbite.model.enums.PaymentMethod;

/**
 * Factory returning a polymorphic {@link PaymentStrategy} for the selected {@link PaymentMethod}.
 */
public final class PaymentFactory {

    private PaymentFactory() {
    }

    public static PaymentStrategy create(PaymentMethod method) {
        if (method == null) {
            throw new IllegalArgumentException("Payment method is required.");
        }
        return switch (method) {
            case CAMPUS_WALLET -> new WalletPayment();
            case UPI -> new UpiPayment();
            case CASH_COUNTER -> new CashCounterPayment();
        };
    }
}
