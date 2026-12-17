package com.campusbite.util;

import com.campusbite.config.SecurityConstants;

import java.util.Set;
import java.util.TreeSet;

/**
 * String manipulation and wrapper-class validation helpers.
 *
 * <p>Demonstrates Module 3 (String constructors, length, char extraction, comparison,
 * modification) and Module 4 ({@link Character} and {@link Boolean} wrapper operations).
 */
public final class StringValidator {

    private StringValidator() {
    }

    public static boolean isNotBlank(String value) {
        return value != null && value.trim().length() > 0;
    }

    /**
     * Converts {@code char[]} from Swing {@code JPasswordField} using a String constructor,
     * validates length, and checks letter + digit presence via {@link Character} wrappers.
     */
    public static boolean isValidPassword(char[] passwordChars) {
        if (passwordChars == null || passwordChars.length < SecurityConstants.MIN_PASSWORD_LENGTH) {
            return false;
        }
        String password = new String(passwordChars); // String constructor from char[]
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char ch : password.toCharArray()) {
            if (Character.isLetter(ch)) {
                hasLetter = true;
            } else if (Character.isDigit(ch)) {
                hasDigit = true;
            }
        }
        return Boolean.logicalAnd(hasLetter, hasDigit);
    }

    /**
     * Validates student roll numbers such as "CS202501" (must start with letters and contain digits).
     */
    public static boolean isValidRollNumber(String rollNo) {
        if (!isNotBlank(rollNo)) {
            return false;
        }
        String normalized = rollNo.trim().toUpperCase();
        if (normalized.length() < 4 || !Character.isLetter(normalized.charAt(0))) {
            return false;
        }
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (!Character.isLetterOrDigit(ch)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Validates token codes formatted like "CB-20261215-001" using {@code startsWith} and {@code substring}.
     */
    public static boolean isValidTokenCode(String tokenCode) {
        if (!isNotBlank(tokenCode)) {
            return false;
        }
        String trimmed = tokenCode.trim().toUpperCase();
        if (!trimmed.startsWith(SecurityConstants.TOKEN_PREFIX + "-")) {
            return false;
        }
        String[] parts = trimmed.split("-");
        if (parts.length != 3 || parts[1].length() != 8 || parts[2].length() < 3) {
            return false;
        }
        String sequencePart = parts[2].substring(0, 3);
        for (char c : sequencePart.toCharArray()) {
            if (!Character.isDigit(c)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Parses comma-separated dietary tags into a naturally sorted {@link TreeSet}.
     */
    public static Set<String> parseDietaryTags(String rawTags) {
        Set<String> tags = new TreeSet<>();
        if (!isNotBlank(rawTags)) {
            return tags;
        }
        String[] tokens = rawTags.split(",");
        for (String token : tokens) {
            String clean = token.trim().replaceAll("\\s+", " ").toUpperCase();
            if (!clean.isEmpty()) {
                tags.add(clean);
            }
        }
        return tags;
    }

    /**
     * Generates initials (e.g., "Ananya Sharma" -> "AS") using {@code charAt} and {@code Character.toUpperCase}.
     */
    public static String extractInitials(String fullName) {
        if (!isNotBlank(fullName)) {
            return "U";
        }
        String[] words = fullName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, words.length); i++) {
            sb.append(Character.toUpperCase(words[i].charAt(0)));
        }
        return sb.toString();
    }

    /**
     * Fixed-width header extraction using {@code String.getChars} for thermal receipt formatting.
     */
    public static String truncateWithGetChars(String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        String cleaned = text.trim();
        if (cleaned.length() <= maxWidth) {
            return cleaned;
        }
        char[] buffer = new char[maxWidth];
        cleaned.getChars(0, maxWidth - 3, buffer, 0);
        buffer[maxWidth - 3] = '.';
        buffer[maxWidth - 2] = '.';
        buffer[maxWidth - 1] = '.';
        return new String(buffer);
    }

    /**
     * Sanitizes filenames for safe receipt saving via {@code replaceAll}.
     */
    public static String sanitizeFilename(String input) {
        if (!isNotBlank(input)) {
            return "receipt.txt";
        }
        String safe = input.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.endsWith(".txt") ? safe : safe + ".txt";
    }
}
