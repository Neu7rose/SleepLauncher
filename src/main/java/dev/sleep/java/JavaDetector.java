package dev.sleep.java;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class JavaDetector {
    private final JavaProbe probe = new JavaProbe();

    public List<JavaInstallation> detect() {
        Set<Path> candidates = new LinkedHashSet<>();
        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isBlank()) candidates.add(Path.of(javaHome, "bin", executableName()));
        String path = System.getenv("PATH");
        if (path != null) for (String item : path.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (!item.isBlank()) candidates.add(Path.of(item, executableName()));
        }
        candidates.add(Path.of(System.getProperty("java.home"), "bin", executableName()));
        List<JavaInstallation> found = new ArrayList<>();
        for (Path candidate : candidates) {
            if (!Files.isRegularFile(candidate)) continue;
            try { found.add(probe.probe(candidate, false)); } catch (Exception ignored) {}
        }
        return found.stream().distinct().toList();
    }

    private String executableName() { return System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java"; }
}
