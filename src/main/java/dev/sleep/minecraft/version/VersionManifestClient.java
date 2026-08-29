package dev.sleep.minecraft.version;

import dev.sleep.BuildInfo;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;

public final class VersionManifestClient {
    private static final URI MANIFEST = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json");
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static volatile CachedManifest cache;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final VersionManifestParser parser = new VersionManifestParser();

    public MinecraftVersionManifest fetch() throws IOException, InterruptedException {
        CachedManifest current = cache;
        if (current != null && Duration.between(current.loadedAt(), Instant.now()).compareTo(CACHE_TTL) < 0) {
            return current.manifest();
        }
        synchronized (VersionManifestClient.class) {
            current = cache;
            if (current != null && Duration.between(current.loadedAt(), Instant.now()).compareTo(CACHE_TTL) < 0) {
                return current.manifest();
            }
            HttpRequest request = HttpRequest.newBuilder(MANIFEST)
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION)
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IOException("Minecraft manifest HTTP " + response.statusCode());
            MinecraftVersionManifest manifest = parser.parse(response.body());
            cache = new CachedManifest(manifest, Instant.now());
            return manifest;
        }
    }

    private record CachedManifest(MinecraftVersionManifest manifest, Instant loadedAt) { }
}
