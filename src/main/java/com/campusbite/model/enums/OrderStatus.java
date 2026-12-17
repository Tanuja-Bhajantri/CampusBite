package com.campusbite.model.enums;

/**
 * Order lifecycle states and valid transition rules.
 * Demonstrates Module 4 Enumerations with state-machine behavior.
 */
public enum OrderStatus {
    PLACED("Placed"),
    PREPARING("Preparing"),
    READY("Ready for Pickup"),
    COMPLETED("Completed / Delivered"),
    CANCELLED("Cancelled");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Validates allowed lifecycle transitions (e.g., COMPLETED orders cannot move backward).
     */
    public boolean canTransitionTo(OrderStatus next) {
        if (next == null || this == next) {
            return false;
        }
        return switch (this) {
            case PLACED -> next == PREPARING || next == CANCELLED;
            case PREPARING -> next == READY || next == CANCELLED;
            case READY -> next == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
