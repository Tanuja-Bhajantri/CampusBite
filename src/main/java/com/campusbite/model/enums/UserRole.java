package com.campusbite.model.enums;

/**
 * Defines user roles supported in CampusBite.
 * Demonstrates Module 4 Enumerations with fields and methods.
 */
public enum UserRole {
    STUDENT("Student Portal"),
    ADMIN("Admin Canteen Console");

    private final String portalLabel;

    UserRole(String portalLabel) {
        this.portalLabel = portalLabel;
    }

    public String getPortalLabel() {
        return portalLabel;
    }
}
