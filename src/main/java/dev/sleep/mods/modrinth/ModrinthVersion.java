package dev.sleep.mods.modrinth;

import java.util.List;

public record ModrinthVersion(
        String id,
        String projectId,
        String name,
        String versionNumber,
        List<ModrinthFile> files,
        List<ModrinthDependency> dependencies
) {
    public ModrinthVersion {
        files = files == null ? List.of() : List.copyOf(files);
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
    }

    public ModrinthFile primaryFile() {
        return files.stream().filter(ModrinthFile::primary).findFirst()
                .orElseGet(() -> files.isEmpty() ? null : files.getFirst());
    }
}
