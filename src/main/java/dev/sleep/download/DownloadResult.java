package dev.sleep.download;

import java.nio.file.Path;

public record DownloadResult(Path file, long bytes, boolean reusedExistingFile) {}
