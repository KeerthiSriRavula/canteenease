package com.canteenease.util;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Common input validation helpers used across services and servlets.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ValidationUtil() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isPositiveInt(Integer value) {
        return value != null && value > 0;
    }

    public static boolean isPositiveDecimal(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    public static int parsePositiveIntOrThrow(String raw, String fieldName) {
        try {
            int val = Integer.parseInt(raw);
            if (val <= 0) {
                throw new AppException(400, fieldName + " must be a positive integer.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new AppException(400, "Invalid " + fieldName + ".");
        }
    }
}
