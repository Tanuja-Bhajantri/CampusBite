package com.campusbite.config;

/**
 * Central application constants and configuration values.
 *
 * <p>Demonstrates Module 1 concepts: {@code static}, {@code final}, primitive data types,
 * one-dimensional arrays, and a {@code static} initialization block.
 */
public final class AppConstants {

    public static final String APP_NAME = "CampusBite";
    public static final String APP_SUBTITLE = "Smart Campus Canteen & Token Billing System";
    public static final String APP_VERSION = "1.0.0";

    // Primitive types & constants (Module 1)
    public static final double GST_RATE = 0.05;          // 5% campus canteen GST
    public static final double STUDENT_COMBO_DISCOUNT = 0.05;
    public static final char CURRENCY_SYMBOL = '₹';
    public static final char VEG_BADGE = 'V';
    public static final char NON_VEG_BADGE = 'N';
    public static final byte DEFAULT_COUNTER_BOOTH = 1;
    public static final short MAX_CART_UNDO_HISTORY = 25;
    public static final int DEFAULT_PREP_MINUTES = 5;
    public static final long POLL_INTERVAL_MS = 4000L;

    // One-dimensional arrays (Module 1)
    public static final String[] PAYMENT_MODE_LABELS = {
            "CAMPUS_WALLET", "UPI", "CASH_COUNTER"
    };

    public static final String[] JAVA_BUZZWORDS = {
            "Simple", "Object-Oriented", "Platform-Independent (Bytecode)",
            "Secured", "Robust", "Architecture-Neutral", "Multithreaded", "Dynamic"
    };

    // Runtime file/folder paths (initialized via static block)
    public static final String DEFAULT_DB_PATH;
    public static final String RECEIPTS_DIR = "receipts";
    public static final String EXPORTS_DIR = "exports";
    public static final String LOGS_DIR = "logs";

    static {
        // Static initializer demonstrates Module 1 static block execution on class load
        DEFAULT_DB_PATH = "data/campusbite.db";
    }

    private AppConstants() {
        // Prevent instantiation of utility constants class
    }
}
