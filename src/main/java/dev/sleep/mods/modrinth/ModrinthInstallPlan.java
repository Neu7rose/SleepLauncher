package dev.sleep.mods.modrinth;

import java.util.List;

public record ModrinthInstallPlan(
        ModrinthContentType contentType,
        ModrinthInstallEntry primary,
        List<ModrinthInstallEntry> requiredDependencies,
        List<ModrinthInstallEntry> optionalDependencies
) {
    public ModrinthInstallPlan {
        requiredDependencies = List.copyOf(requiredDependencies);
        optionalDependencies = List.copyOf(optionalDependencies);
    }
}
