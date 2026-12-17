package com.campusbite.exception;

/**
 * Thrown when an admin attempts to create or rename a menu item using a duplicate item name.
 */
public class DuplicateMenuItemException extends CampusBiteException {

    public DuplicateMenuItemException(String itemName) {
        super("MENU_001", "A menu item named '" + itemName + "' already exists.");
    }
}
