package com.campusbite.exception;

/**
 * Thrown when an invalid order status transition is requested (for example, COMPLETED to PREPARING).
 */
public class InvalidOrderStateException extends CampusBiteException {

    public InvalidOrderStateException(String message) {
        super("ORDER_001", message);
    }
}
