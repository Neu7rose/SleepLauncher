package dev.sleep.java;

import java.nio.file.Path;

public record JavaInstallation(Path executable, Path home, int majorVersion, String version, String vendor,
                               JavaArchitecture architecture, boolean managed) {}
