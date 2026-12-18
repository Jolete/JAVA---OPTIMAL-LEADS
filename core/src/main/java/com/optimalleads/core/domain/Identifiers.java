package com.optimalleads.core.domain;

import java.util.UUID;
import java.util.regex.Pattern;

public final class Identifiers {
    private static final UUID EMPTY = new UUID(0, 0);
    private static final Pattern UUID_FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private Identifiers() {}

    public static String requireNonBlank(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Identifier must not be blank");
        }
        return value;
    }

    public static Integer requirePositive(Integer value) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("Identifier must be positive");
        }
        return value;
    }

    public static Long requirePositive(Long value) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("Identifier must be positive");
        }
        return value;
    }

    public static UUID requireNonEmpty(UUID value) {
        if (value == null || EMPTY.equals(value)) {
            throw new IllegalArgumentException("Identifier must be a non-empty UUID");
        }
        return value;
    }

    public static boolean isValidUuid(String value) {
        return value != null && UUID_FORMAT.matcher(value).matches() && !EMPTY.toString().equals(value);
    }

    public static UUID parseUuid(String value) {
        if (!isValidUuid(value)) {
            throw new IllegalArgumentException("Identifier must be a non-empty canonical UUID");
        }
        return UUID.fromString(value);
    }
}
