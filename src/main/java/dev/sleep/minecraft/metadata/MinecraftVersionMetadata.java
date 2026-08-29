package dev.sleep.minecraft.metadata;

import dev.sleep.minecraft.argument.ConditionalArgument;
import dev.sleep.minecraft.library.MinecraftLibrary;
import dev.sleep.minecraft.logging.MinecraftLoggingConfiguration;
import java.util.List;

public record MinecraftVersionMetadata(
        String id,
        String type,
        String mainClass,
        String assets,
        AssetIndexReference assetIndex,
        DownloadInfo client,
        JavaVersionInfo javaVersion,
        List<MinecraftLibrary> libraries,
        List<ConditionalArgument> jvmArguments,
        List<ConditionalArgument> gameArguments,
        String legacyMinecraftArguments,
        MinecraftLoggingConfiguration logging,
        String inheritsFrom
) {
    public MinecraftVersionMetadata {
        libraries = libraries == null ? List.of() : List.copyOf(libraries);
        jvmArguments = jvmArguments == null ? List.of() : List.copyOf(jvmArguments);
        gameArguments = gameArguments == null ? List.of() : List.copyOf(gameArguments);
        if (javaVersion == null) javaVersion = new JavaVersionInfo("legacy", 8);
    }
}
