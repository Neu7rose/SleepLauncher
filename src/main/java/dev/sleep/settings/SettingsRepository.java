package dev.sleep.settings;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.storage.AtomicFiles;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

public final class SettingsRepository {
    private final Path file;
    private final ObjectMapper mapper = JsonSupport.mapper();

    public SettingsRepository(Path configDirectory) {
        this.file = configDirectory.resolve("settings.json").toAbsolutePath().normalize();
    }

    public synchronized LauncherSettings load() throws IOException {
        if (!Files.isRegularFile(file)) return LauncherSettings.defaults();
        try {
            LauncherSettings settings = mapper.readValue(file.toFile(), LauncherSettings.class);
            if (settings.schemaVersion() > LauncherSettings.CURRENT_SCHEMA) {
                throw new IOException("Settings schema is newer than this Sleep Launcher build");
            }
            return settings;
        } catch (JsonProcessingException e) {
            preserveCorruptFile();
            return LauncherSettings.defaults();
        }
    }

    public synchronized void save(LauncherSettings settings) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), settings);
        AtomicFiles.force(temporary);
        AtomicFiles.replace(temporary, file);
    }

    private void preserveCorruptFile() throws IOException {
        Path target = file.resolveSibling("settings.corrupt-" + Instant.now().toEpochMilli() + ".json");
        Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
