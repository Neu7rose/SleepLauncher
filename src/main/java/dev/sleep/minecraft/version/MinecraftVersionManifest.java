package dev.sleep.minecraft.version;

import java.util.List;

public record MinecraftVersionManifest(String latestRelease, String latestSnapshot, List<MinecraftVersionReference> versions) {}
