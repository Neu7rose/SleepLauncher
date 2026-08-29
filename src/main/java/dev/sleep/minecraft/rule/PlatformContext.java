package dev.sleep.minecraft.rule;

public record PlatformContext(OperatingSystem os, String architecture, String version) {
    public static PlatformContext current() {
        return new PlatformContext(OperatingSystem.current(), System.getProperty("os.arch", "unknown"), System.getProperty("os.version", ""));
    }
}
