package dev.sleep.minecraft.metadata;

import java.net.URI;

public record AssetIndexReference(String id, String sha1, Long size, Long totalSize, URI uri) {}
