package dev.sleep.java;

import dev.sleep.download.DownloadManager;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class JavaManager {
    private final SleepDirectories directories;
    private final JavaDetector detector = new JavaDetector();
    private final JavaProbe probe = new JavaProbe();
    private final ManagedJavaInstaller installer;
    private volatile List<JavaInstallation> cachedInstallations;

    public JavaManager(SleepDirectories directories, DownloadManager downloads) {
        this.directories = directories;
        this.installer = new ManagedJavaInstaller(directories, downloads);
    }

    public JavaInstallation resolve(int major, String executableOverride) throws IOException, InterruptedException {
        if (executableOverride != null && !executableOverride.isBlank()) {
            JavaInstallation override = probe.probe(Path.of(executableOverride), false);
            if (override.majorVersion() != major) {
                throw new IOException("Configured Java is version " + override.majorVersion() + ", but Minecraft requires Java " + major);
            }
            return override;
        }
        return resolve(major);
    }

    public JavaInstallation resolve(int major) throws IOException, InterruptedException {
        List<JavaInstallation> detected = detectAll();
        List<JavaInstallation> managed = detected.stream().filter(JavaInstallation::managed).filter(j -> j.majorVersion() == major).toList();
        if (!managed.isEmpty()) return managed.getFirst();
        List<JavaInstallation> system = detected.stream().filter(j -> !j.managed()).filter(j -> j.majorVersion() == major).toList();
        if (!system.isEmpty()) return system.getFirst();
        JavaInstallation installed = installer.install(major, currentArchitecture());
        synchronized (this) {
            List<JavaInstallation> updated = new ArrayList<>(cachedInstallations == null ? List.of() : cachedInstallations);
            updated.removeIf(j -> j.executable().equals(installed.executable()));
            updated.add(installed);
            cachedInstallations = sortedDistinct(updated);
        }
        return installed;
    }

    public List<JavaInstallation> detectAll() {
        List<JavaInstallation> cache = cachedInstallations;
        if (cache != null && cache.stream().allMatch(j -> Files.isRegularFile(j.executable()))) return cache;
        synchronized (this) {
            cache = cachedInstallations;
            if (cache != null && cache.stream().allMatch(j -> Files.isRegularFile(j.executable()))) return cache;
            List<JavaInstallation> all = new ArrayList<>(detectManaged());
            all.addAll(detector.detect());
            cachedInstallations = sortedDistinct(all);
            return cachedInstallations;
        }
    }

    public void invalidateCache() {
        cachedInstallations = null;
    }

    private List<JavaInstallation> sortedDistinct(List<JavaInstallation> values) {
        return values.stream().distinct().sorted(Comparator.comparingInt(JavaInstallation::majorVersion)).toList();
    }

    private List<JavaInstallation> detectManaged() {
        if (!Files.isDirectory(directories.javaRuntimes())) return List.of();
        try (var stream = Files.find(directories.javaRuntimes(), 8, (p,a) -> a.isRegularFile() && p.getFileName().toString().equalsIgnoreCase("java.exe"))) {
            return stream.map(p -> { try { return probe.probe(p, true); } catch (IOException e) { return null; } }).filter(java.util.Objects::nonNull).toList();
        } catch (IOException e) { return List.of(); }
    }

    private JavaArchitecture currentArchitecture() {
        JavaArchitecture arch = JavaArchitecture.parse(System.getProperty("os.arch"));
        if (arch == JavaArchitecture.X86 || arch == JavaArchitecture.UNKNOWN) return JavaArchitecture.X64;
        return arch;
    }
}
