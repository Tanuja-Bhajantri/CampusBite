package com.campusbite.exception;

/**
 * Wraps JDBC / SQLite persistence errors cleanly for the service and UI layers.
 */
public class DatabaseOperationException extends CampusBiteException {

    public DatabaseOperationException(String message, Throwable cause) {
        super("DB_001", message, cause);
    }

    public DatabaseOperationException(String message) {
        super("DB_001", message);
    }
}
