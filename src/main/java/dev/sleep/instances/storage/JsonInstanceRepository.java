package dev.sleep.instances.storage;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.storage.AtomicFiles;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class JsonInstanceRepository implements InstanceRepository {
    private static final String FILE_NAME = "instance.json";
    private final Path instancesRoot;
    private final ObjectMapper mapper = JsonSupport.mapper();

    public JsonInstanceRepository(Path instancesRoot) {
        this.instancesRoot = instancesRoot.toAbsolutePath().normalize();
    }

    @Override
    public List<MinecraftInstance> findAll() throws IOException {
        Files.createDirectories(instancesRoot);
        List<MinecraftInstance> result = new ArrayList<>();
        try (var stream = Files.list(instancesRoot)) {
            for (Path child : stream.filter(path -> Files.isDirectory(path) && !path.getFileName().toString().startsWith(".")).toList()) {
                Path file = child.resolve(FILE_NAME);
                if (!Files.isRegularFile(file)) continue;
                try {
                    result.add(mapper.readValue(file.toFile(), MinecraftInstance.class));
                } catch (JsonProcessingException ignored) {
                    preserveCorrupt(file);
                }
            }
        }
        result.sort(Comparator.comparing(MinecraftInstance::lastPlayedAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MinecraftInstance::createdAt, Comparator.reverseOrder()));
        return List.copyOf(result);
    }

    @Override
    public Optional<MinecraftInstance> findById(String id) throws IOException {
        Path file = instanceDirectory(id).resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            return Optional.of(mapper.readValue(file.toFile(), MinecraftInstance.class));
        } catch (JsonProcessingException e) {
            preserveCorrupt(file);
            return Optional.empty();
        }
    }

    @Override
    public void save(MinecraftInstance instance) throws IOException {
        Path directory = instanceDirectory(instance.id());
        createLayout(directory);
        Path file = directory.resolve(FILE_NAME);
        Path temporary = directory.resolve(FILE_NAME + ".tmp");
        mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), instance);
        AtomicFiles.force(temporary);
        AtomicFiles.replace(temporary, file);
    }

    @Override
    public void delete(String id) throws IOException {
        Path directory = instanceDirectory(id);
        if (!Files.exists(directory)) return;
        Path trash = instancesRoot.resolve(".trash");
        Files.createDirectories(trash);
        Path target = trash.resolve(id + "-" + System.currentTimeMillis());
        try {
            Files.move(directory, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(directory, target);
        }
    }

    public Path directoryFor(String id) { return instanceDirectory(id); }

    private void createLayout(Path directory) throws IOException {
        for (String relative : List.of("game/mods", "game/config", "game/saves", "game/resourcepacks",
                "game/shaderpacks", "game/screenshots", "game/logs", "runtime/natives", "temp")) {
            Files.createDirectories(directory.resolve(relative));
        }
    }

    private void preserveCorrupt(Path file) throws IOException {
        if (!Files.exists(file)) return;
        Files.move(file, file.resolveSibling("instance.corrupt-" + Instant.now().toEpochMilli() + ".json"),
                StandardCopyOption.REPLACE_EXISTING);
    }

    private Path instanceDirectory(String id) {
        if (id == null || !id.matches("[0-9a-fA-F-]{36}")) throw new IllegalArgumentException("Invalid instance id");
        Path path = instancesRoot.resolve(id).normalize();
        if (!path.startsWith(instancesRoot) || path.equals(instancesRoot)) throw new SecurityException("Instance path escaped root");
        return path;
    }
}
