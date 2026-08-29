package dev.sleep.mods.modrinth;

import java.net.URI;

public record ModrinthFile(
        URI uri,
        String filename,
        long size,
        String sha1,
        boolean primary
) { }
