package com.campusbite.exception;

/**
 * Thrown when a student attempts checkout or undo on an empty shopping cart.
 */
public class EmptyCartException extends CampusBiteException {

    public EmptyCartException(String message) {
        super("CART_001", message);
    }
}
