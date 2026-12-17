package com.campusbite.exception;

/**
 * Base checked exception for CampusBite domain and infrastructure errors.
 *
 * <p>Demonstrates Module 3 concepts: user-defined checked exceptions, constructors,
 * {@code super} constructor chaining, and {@code errorCode} encapsulation.
 */
public class CampusBiteException extends Exception {

    private final String errorCode;

    public CampusBiteException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public CampusBiteException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
