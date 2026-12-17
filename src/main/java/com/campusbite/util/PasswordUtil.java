package com.campusbite.util;

import com.campusbite.config.SecurityConstants;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Utility for SHA-256 salted password hashing used when seeding and verifying user accounts.
 */
public final class PasswordUtil {

    private PasswordUtil() {
    }

    public static String hash(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("Password cannot be null.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(SecurityConstants.HASH_ALGORITHM);
            String salted = SecurityConstants.STATIC_SALT + ":" + rawPassword;
            byte[] encoded = digest.digest(salted.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(encoded.length * 2);
            for (byte b : encoded) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Hash algorithm unavailable: " + SecurityConstants.HASH_ALGORITHM, e);
        }
    }
}
