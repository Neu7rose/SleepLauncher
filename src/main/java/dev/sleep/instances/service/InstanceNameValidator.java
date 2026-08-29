package dev.sleep.instances.service;

public final class InstanceNameValidator {
    private static final int MAX_CODE_POINTS = 64;

    private InstanceNameValidator() {}

    public static String normalize(String name) {
        if (name == null) throw new IllegalArgumentException("Instance name cannot be null");
        String value = name.trim();
        if (value.isBlank()) throw new IllegalArgumentException("Instance name cannot be empty");
        if (value.codePointCount(0, value.length()) > MAX_CODE_POINTS) {
            throw new IllegalArgumentException("Instance name is too long");
        }
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Instance name contains control characters");
        }
        return value;
    }
}
