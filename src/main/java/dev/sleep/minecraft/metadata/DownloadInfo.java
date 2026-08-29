package dev.sleep.minecraft.metadata;

import java.net.URI;

public record DownloadInfo(String path, String sha1, Long size, URI uri) {}
