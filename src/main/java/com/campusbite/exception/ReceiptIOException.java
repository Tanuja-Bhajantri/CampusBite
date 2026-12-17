package com.campusbite.exception;

/**
 * Wraps file I/O errors encountered when writing or reading receipts and CSV exports.
 */
public class ReceiptIOException extends CampusBiteException {

    public ReceiptIOException(String message, Throwable cause) {
        super("IO_001", message, cause);
    }
}
