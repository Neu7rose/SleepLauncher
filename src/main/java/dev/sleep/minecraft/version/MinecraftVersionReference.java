package dev.sleep.minecraft.version;

import java.net.URI;

public record MinecraftVersionReference(String id, String type, URI metadataUri, String sha1) {}
