package com.campusbite.model.enums;

/**
 * Lifecycle states for automatic pickup tokens (e.g., CB-20261215-001).
 */
public enum TokenStatus {
    WAITING("Waiting in Queue"),
    IN_PROGRESS("Being Prepared"),
    READY_FOR_PICKUP("Ready for Pickup"),
    COLLECTED("Collected"),
    EXPIRED("Expired / Cancelled");

    private final String description;

    TokenStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
