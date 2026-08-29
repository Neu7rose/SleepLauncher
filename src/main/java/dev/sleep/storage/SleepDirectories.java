package dev.sleep.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public record SleepDirectories(
        Path root,
        Path config,
        Path instances,
        Path cache,
        Path versions,
        Path assets,
        Path libraries,
        Path javaRuntimes,
        Path logs,
        Path temp,
        Path downloads,
        Path update
) {
    public static SleepDirectories resolve() {
        String localAppData = System.getenv("LOCALAPPDATA");
        Path root = localAppData != null && !localAppData.isBlank()
                ? Path.of(localAppData, "SleepLauncher")
                : Path.of(System.getProperty("user.home"), ".sleep-launcher");

        return new SleepDirectories(
                root,
                root.resolve("config"),
                root.resolve("instances"),
                root.resolve("cache"),
                root.resolve("versions"),
                root.resolve("assets"),
                root.resolve("libraries"),
                root.resolve("java"),
                root.resolve("logs"),
                root.resolve("temp"),
                root.resolve("downloads"),
                root.resolve("update")
        );
    }

    public void createRequiredDirectories() throws IOException {
        for (Path path : new Path[]{config, instances, cache, versions, assets, libraries,
                javaRuntimes, logs, temp, downloads, update}) {
            Files.createDirectories(path);
        }
    }
}
