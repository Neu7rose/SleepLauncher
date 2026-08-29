package dev.sleep.mods.modrinth;

public record ModrinthProject(
        String id,
        String slug,
        String title,
        String description,
        String author,
        long downloads
) { }
