package dev.sleep.download;

import java.time.Duration;

public record DownloadProgress(long downloadedBytes, Long totalBytes, double bytesPerSecond, Duration eta) {
    public double fraction() {
        if (totalBytes == null || totalBytes <= 0) return -1;
        return Math.min(1.0, downloadedBytes / (double) totalBytes);
    }
}
