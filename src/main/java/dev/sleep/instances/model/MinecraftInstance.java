package dev.sleep.instances.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record MinecraftInstance(
        String id,
        String name,
        String minecraftVersion,
        LoaderType loader,
        String loaderVersion,
        Instant createdAt,
        Instant lastPlayedAt,
        boolean favorite,
        InstanceInstallationState installationState,
        int minimumMemoryMb,
        int maximumMemoryMb,
        String preferredAccountId,
        long playTimeSeconds,
        List<String> jvmArguments,
        List<String> gameArguments,
        String javaExecutableOverride,
        String notes
) {
    public MinecraftInstance {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(minecraftVersion, "minecraftVersion");
        Objects.requireNonNull(loader, "loader");
        if (createdAt == null) createdAt = Instant.now();
        name = name.trim();
        minecraftVersion = minecraftVersion.trim();
        if (name.isBlank()) throw new IllegalArgumentException("Instance name cannot be blank");
        if (minecraftVersion.isBlank()) throw new IllegalArgumentException("Minecraft version cannot be blank");
        if (loader == LoaderType.VANILLA) loaderVersion = null;
        if (installationState == null) installationState = InstanceInstallationState.NOT_INSTALLED;
        if (minimumMemoryMb < 256) minimumMemoryMb = 512;
        if (maximumMemoryMb < minimumMemoryMb) maximumMemoryMb = Math.max(4096, minimumMemoryMb);
        if (playTimeSeconds < 0) playTimeSeconds = 0;
        jvmArguments = jvmArguments == null ? List.of() : List.copyOf(jvmArguments);
        gameArguments = gameArguments == null ? List.of() : List.copyOf(gameArguments);
        if (javaExecutableOverride != null && javaExecutableOverride.isBlank()) javaExecutableOverride = null;
        if (notes != null && notes.isBlank()) notes = null;
    }

    public MinecraftInstance withInstallationState(InstanceInstallationState state) {
        return copy(name, minecraftVersion, loader, loaderVersion, lastPlayedAt, favorite, state,
                minimumMemoryMb, maximumMemoryMb, preferredAccountId, playTimeSeconds,
                jvmArguments, gameArguments, javaExecutableOverride, notes);
    }

    public MinecraftInstance withLastPlayed(Instant when, long additionalSeconds) {
        return copy(name, minecraftVersion, loader, loaderVersion, when, favorite, installationState,
                minimumMemoryMb, maximumMemoryMb, preferredAccountId,
                Math.max(0, playTimeSeconds + additionalSeconds), jvmArguments, gameArguments,
                javaExecutableOverride, notes);
    }

    public MinecraftInstance withPreferredAccount(String accountId) {
        return copy(name, minecraftVersion, loader, loaderVersion, lastPlayedAt, favorite, installationState,
                minimumMemoryMb, maximumMemoryMb, accountId, playTimeSeconds,
                jvmArguments, gameArguments, javaExecutableOverride, notes);
    }

    public MinecraftInstance withConfiguration(
            String newName,
            int minimumMb,
            int maximumMb,
            List<String> newJvmArguments,
            List<String> newGameArguments,
            String javaOverride,
            String newNotes) {
        return copy(normalizeName(newName), minecraftVersion, loader, loaderVersion, lastPlayedAt, favorite,
                installationState, minimumMb, maximumMb, preferredAccountId, playTimeSeconds,
                newJvmArguments, newGameArguments, javaOverride, newNotes);
    }


    public MinecraftInstance withDefinition(String newName, String newMinecraftVersion, LoaderType newLoader, String newLoaderVersion) {
        String normalizedName = normalizeName(newName);
        if (newMinecraftVersion == null || newMinecraftVersion.trim().isBlank()) throw new IllegalArgumentException("Minecraft version cannot be blank");
        Objects.requireNonNull(newLoader, "loader");
        String normalizedLoaderVersion = newLoader == LoaderType.VANILLA ? null : (newLoaderVersion == null ? null : newLoaderVersion.trim());
        if (newLoader != LoaderType.VANILLA && (normalizedLoaderVersion == null || normalizedLoaderVersion.isBlank())) {
            throw new IllegalArgumentException("Loader version is required");
        }
        boolean changed = !minecraftVersion.equals(newMinecraftVersion.trim()) || loader != newLoader || !Objects.equals(loaderVersion, normalizedLoaderVersion);
        return new MinecraftInstance(id, normalizedName, newMinecraftVersion.trim(), newLoader, normalizedLoaderVersion,
                createdAt, lastPlayedAt, favorite, changed ? InstanceInstallationState.NOT_INSTALLED : installationState,
                minimumMemoryMb, maximumMemoryMb, preferredAccountId, playTimeSeconds,
                jvmArguments, gameArguments, javaExecutableOverride, notes);
    }

    public MinecraftInstance withFavorite(boolean value) {
        return copy(name, minecraftVersion, loader, loaderVersion, lastPlayedAt, value, installationState,
                minimumMemoryMb, maximumMemoryMb, preferredAccountId, playTimeSeconds,
                jvmArguments, gameArguments, javaExecutableOverride, notes);
    }

    private MinecraftInstance copy(
            String copyName, String copyMinecraftVersion, LoaderType copyLoader, String copyLoaderVersion,
            Instant copyLastPlayedAt, boolean copyFavorite, InstanceInstallationState copyState,
            int copyMinimumMemoryMb, int copyMaximumMemoryMb, String copyPreferredAccountId,
            long copyPlayTimeSeconds, List<String> copyJvmArguments, List<String> copyGameArguments,
            String copyJavaExecutableOverride, String copyNotes) {
        return new MinecraftInstance(id, copyName, copyMinecraftVersion, copyLoader, copyLoaderVersion,
                createdAt, copyLastPlayedAt, copyFavorite, copyState, copyMinimumMemoryMb,
                copyMaximumMemoryMb, copyPreferredAccountId, copyPlayTimeSeconds,
                copyJvmArguments, copyGameArguments, copyJavaExecutableOverride, copyNotes);
    }

    private static String normalizeName(String value) {
        if (value == null || value.trim().isBlank()) throw new IllegalArgumentException("Instance name cannot be blank");
        return value.trim();
    }
}
