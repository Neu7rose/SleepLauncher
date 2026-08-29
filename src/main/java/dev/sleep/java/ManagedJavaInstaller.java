package dev.sleep.java;

import dev.sleep.download.DownloadManager;
import dev.sleep.download.DownloadRequest;
import dev.sleep.security.SafeZipExtractor;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;

public final class ManagedJavaInstaller {
    private final SleepDirectories directories;
    private final DownloadManager downloads;
    private final ManagedJavaMetadataClient metadata = new ManagedJavaMetadataClient();
    private final SafeZipExtractor extractor = new SafeZipExtractor();
    private final JavaProbe probe = new JavaProbe();

    public ManagedJavaInstaller(SleepDirectories directories, DownloadManager downloads) { this.directories = directories; this.downloads = downloads; }

    public JavaInstallation install(int major, JavaArchitecture arch) throws IOException, InterruptedException {
        ManagedJavaPackage pkg = metadata.resolve(major, arch);
        Path archive = directories.downloads().resolve("java").resolve(pkg.fileName());
        downloads.downloadBlocking(DownloadRequest.verified(pkg.uri(), archive, pkg.size(), pkg.checksum()), null);
        Path staging = directories.javaRuntimes().resolve(".installing").resolve(UUID.randomUUID().toString());
        try {
            extractor.extract(archive, staging, SafeZipExtractor.Limits.javaRuntime(), Set.of());
            Path executable = findJava(staging);
            JavaInstallation installation = probe.probe(executable, true);
            if (installation.majorVersion() != major || installation.architecture() != arch) throw new IOException("Downloaded Java does not match requested runtime");
            Path home = installation.home().toAbsolutePath().normalize();
            if (!home.startsWith(staging.toAbsolutePath().normalize())) throw new IOException("Runtime home escaped staging");
            Path finalHome = directories.javaRuntimes().resolve("temurin").resolve(Integer.toString(major)).resolve(arch.name().toLowerCase()).resolve(safe(installation.version()));
            Files.createDirectories(finalHome.getParent());
            if (!Files.exists(finalHome)) Files.move(home, finalHome);
            Path finalExe = finalHome.resolve("bin").resolve("java.exe");
            return probe.probe(finalExe, true);
        } finally { deleteTree(staging); }
    }

    private Path findJava(Path root) throws IOException {
        try (var stream = Files.find(root, 6, (path, attrs) -> attrs.isRegularFile() && path.getFileName().toString().equalsIgnoreCase("java.exe")
                && path.getParent() != null && path.getParent().getFileName().toString().equalsIgnoreCase("bin"))) {
            return stream.sorted(Comparator.comparingInt(Path::getNameCount)).findFirst().orElseThrow(() -> new IOException("java.exe missing in runtime archive"));
        }
    }
    private String safe(String value) { return value.replaceAll("[^A-Za-z0-9._+-]", "_"); }
    private void deleteTree(Path path) { if (!Files.exists(path)) return; try (var stream = Files.walk(path)) { stream.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) {} }); } catch (IOException ignored) {} }
}
