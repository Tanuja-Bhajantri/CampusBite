package com.campusbite.exception;

/**
 * Thrown when student or admin authentication fails due to invalid credentials or inactive account.
 */
public class InvalidCredentialsException extends CampusBiteException {

    public InvalidCredentialsException(String message) {
        super("AUTH_001", message);
    }
}
