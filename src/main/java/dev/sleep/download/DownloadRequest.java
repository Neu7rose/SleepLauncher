package dev.sleep.download;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

public record DownloadRequest(URI uri, Path destination, Long expectedSize, Checksum checksum, Duration timeout) {
    public DownloadRequest {
        Objects.requireNonNull(uri); Objects.requireNonNull(destination); Objects.requireNonNull(timeout);
        if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("Only HTTPS downloads are allowed");
        if (uri.getUserInfo() != null) throw new IllegalArgumentException("Credentials in URL are not allowed");
        if (expectedSize != null && expectedSize < 0) throw new IllegalArgumentException("Invalid size");
        if (timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("Invalid timeout");
    }

    public static DownloadRequest verified(URI uri, Path destination, Long size, Checksum checksum) {
        return new DownloadRequest(uri, destination, size, checksum, Duration.ofSeconds(45));
    }
}
