package dev.sleep.minecraft.rule;

public enum OperatingSystem {
    WINDOWS("windows"), LINUX("linux"), MACOS("osx");
    private final String metadataName;
    OperatingSystem(String metadataName) { this.metadataName = metadataName; }
    public String metadataName() { return metadataName; }
    public static OperatingSystem current() {
        String name = System.getProperty("os.name", "").toLowerCase();
        if (name.contains("win")) return WINDOWS;
        if (name.contains("mac")) return MACOS;
        return LINUX;
    }
}
