package com.campusbite.model.enums;

/**
 * Food categories served at the campus canteen.
 * Demonstrates Module 4 Enumerations with custom attributes.
 */
public enum MenuCategory {
    SOUTH_INDIAN("South Indian", 1),
    RICE("Rice", 2),
    NORTH_INDIAN("North Indian", 3),
    BREAKFAST("Breakfast", 4),
    LUNCH("Lunch", 5),
    SNACKS("Snacks", 6),
    BEVERAGES("Beverages", 7),
    COMBO("Combos", 8);

    private final String displayName;
    private final int sortOrder;

    MenuCategory(String displayName, int sortOrder) {
        this.displayName = displayName;
        this.sortOrder = sortOrder;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
