package dev.sleep.java;

public enum JavaArchitecture {
    X64, X86, ARM64, UNKNOWN;
    public static JavaArchitecture parse(String value) {
        if (value == null) return UNKNOWN;
        return switch (value.toLowerCase()) {
            case "amd64", "x86_64", "x64" -> X64;
            case "x86", "i386", "i486", "i586", "i686" -> X86;
            case "aarch64", "arm64" -> ARM64;
            default -> UNKNOWN;
        };
    }
}
