package com.campusbite.config;

/**
 * Immutable security rules and token formatting constants.
 *
 * <p>Declared {@code final} (Module 2: {@code final} with inheritance) so security
 * policies cannot be altered by subclassing.
 */
public final class SecurityConstants {

    public static final int MIN_PASSWORD_LENGTH = 6;
    public static final int MIN_USERNAME_LENGTH = 4;
    public static final String TOKEN_PREFIX = "CB";
    public static final String RECEIPT_PREFIX = "RCPT";
    public static final String HASH_ALGORITHM = "SHA-256";
    public static final String STATIC_SALT = "CampusBite@2026#Salt";

    private SecurityConstants() {
        // Utility class cannot be instantiated
    }
}
