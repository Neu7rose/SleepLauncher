package dev.sleep.security;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class SafeZipExtractor {
    public record Limits(int maxEntries, long maxFileBytes, long maxTotalBytes) {
        public static Limits javaRuntime() { return new Limits(50_000, 768L * 1024 * 1024, 3L * 1024 * 1024 * 1024); }
        public static Limits natives() { return new Limits(20_000, 512L * 1024 * 1024, 2L * 1024 * 1024 * 1024); }
    }

    public void extract(Path archive, Path destination, Limits limits, Set<String> excludedPrefixes) throws IOException {
        Path root = destination.toAbsolutePath().normalize(); Files.createDirectories(root);
        int entries = 0; long total = 0;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > limits.maxEntries()) throw new IOException("Archive contains too many entries");
                String name = entry.getName().replace('\\','/');
                if (name.isBlank() || name.startsWith("/") || name.matches("^[A-Za-z]:.*")) throw new IOException("Unsafe archive entry: " + name);
                boolean excluded = excludedPrefixes != null && excludedPrefixes.stream().anyMatch(name::startsWith);
                if (excluded) continue;
                Path target = root.resolve(name).normalize();
                if (!target.startsWith(root)) throw new IOException("Archive path escaped destination: " + name);
                if (entry.isDirectory()) { Files.createDirectories(target); continue; }
                Files.createDirectories(target.getParent());
                long current = 0;
                try (OutputStream output = new BufferedOutputStream(Files.newOutputStream(target,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE))) {
                    byte[] buffer = new byte[64*1024]; int read;
                    while ((read = zip.read(buffer)) != -1) {
                        current += read; total += read;
                        if (current > limits.maxFileBytes() || total > limits.maxTotalBytes()) throw new IOException("Archive extraction limits exceeded");
                        output.write(buffer,0,read);
                    }
                }
            }
        }
    }
}
