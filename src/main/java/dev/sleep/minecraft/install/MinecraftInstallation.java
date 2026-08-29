package dev.sleep.minecraft.install;

import dev.sleep.minecraft.metadata.MinecraftVersionMetadata;
import java.nio.file.Path;
import java.util.List;

public record MinecraftInstallation(MinecraftVersionMetadata metadata, Path versionJson, Path clientJar,
                                    Path assetIndex, List<Path> classpath, Path loggingConfig, Path nativesDirectory) {}
