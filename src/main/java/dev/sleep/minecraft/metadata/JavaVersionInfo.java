package dev.sleep.minecraft.metadata;

public record JavaVersionInfo(String component, int majorVersion) {
    public JavaVersionInfo { if (majorVersion <= 0) majorVersion = 8; }
}
