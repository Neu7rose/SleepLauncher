package dev.sleep.java;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JavaVersionParser {
    private static final Pattern LEGACY = Pattern.compile("^1\\.(\\d+)(?:\\..*)?$");
    private static final Pattern MODERN = Pattern.compile("^(\\d+)(?:[._+\\-].*)?$");

    private JavaVersionParser() {}

    public static int major(String version) {
        if (version == null || version.isBlank()) throw new IllegalArgumentException("Java version is empty");
        String value = version.trim().replace("\"", "");
        Matcher legacy = LEGACY.matcher(value);
        if (legacy.matches()) return Integer.parseInt(legacy.group(1));
        Matcher modern = MODERN.matcher(value);
        if (modern.matches()) return Integer.parseInt(modern.group(1));
        throw new IllegalArgumentException("Unsupported Java version: " + version);
    }
}
