package com.campusbite.model.enums;

/**
 * Supported payment modes at the campus canteen.
 */
public enum PaymentMethod {
    CAMPUS_WALLET("Campus Wallet"),
    UPI("UPI (Demo Payment)"),
    CASH_COUNTER("Cash at Counter");

    private final String displayName;

    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
