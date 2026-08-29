package dev.sleep.instances.service;

import dev.sleep.instances.model.InstanceId;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.storage.InstanceRepository;
import dev.sleep.instances.storage.JsonInstanceRepository;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class InstanceService {
    private final InstanceRepository repository;

    public InstanceService(InstanceRepository repository) { this.repository = Objects.requireNonNull(repository); }
    public List<MinecraftInstance> findAll() throws IOException { return repository.findAll(); }
    public Optional<MinecraftInstance> findById(String id) throws IOException { return repository.findById(id); }

    public MinecraftInstance create(String name, String minecraftVersion, LoaderType loader, String loaderVersion) throws IOException {
        String normalizedName = InstanceNameValidator.normalize(name);
        if (minecraftVersion == null || minecraftVersion.isBlank()) throw new IllegalArgumentException("Minecraft version is required");
        Objects.requireNonNull(loader, "loader");
        if (loader != LoaderType.VANILLA && (loaderVersion == null || loaderVersion.isBlank())) {
            throw new IllegalArgumentException("Loader version is required");
        }
        MinecraftInstance instance = new MinecraftInstance(
                InstanceId.random().toString(), normalizedName, minecraftVersion.trim(), loader,
                loader == LoaderType.VANILLA ? null : loaderVersion.trim(), Instant.now(), null, false,
                InstanceInstallationState.NOT_INSTALLED, 512, 4096, null, 0,
                List.of(), List.of(), null, null
        );
        repository.save(instance);
        return instance;
    }

    public MinecraftInstance save(MinecraftInstance instance) throws IOException { repository.save(instance); return instance; }

    public MinecraftInstance setInstallationState(String id, InstanceInstallationState state) throws IOException {
        MinecraftInstance current = findById(id).orElseThrow(() -> new IOException("Instance not found: " + id));
        MinecraftInstance updated = current.withInstallationState(state);
        repository.save(updated);
        return updated;
    }

    public MinecraftInstance duplicate(String id, String name) throws IOException {
        MinecraftInstance source = findById(id).orElseThrow(() -> new IOException("Instance not found: " + id));
        MinecraftInstance duplicate = create(name, source.minecraftVersion(), source.loader(), source.loaderVersion());
        Path sourceGame = directoryFor(source.id()).resolve("game");
        Path targetGame = directoryFor(duplicate.id()).resolve("game");
        try {
            copyDirectory(sourceGame, targetGame);
            MinecraftInstance configured = new MinecraftInstance(
                    duplicate.id(), duplicate.name(), source.minecraftVersion(), source.loader(), source.loaderVersion(),
                    duplicate.createdAt(), null, source.favorite(), InstanceInstallationState.NOT_INSTALLED,
                    source.minimumMemoryMb(), source.maximumMemoryMb(), source.preferredAccountId(), 0,
                    source.jvmArguments(), source.gameArguments(), source.javaExecutableOverride(), source.notes());
            repository.save(configured);
            return configured;
        } catch (IOException | RuntimeException e) {
            try { repository.delete(duplicate.id()); } catch (IOException ignored) { }
            throw e;
        }
    }

    public MinecraftInstance importGameDirectory(
            Path sourceGameDirectory,
            String name,
            String minecraftVersion,
            LoaderType loader,
            String loaderVersion) throws IOException {
        Path source = sourceGameDirectory.toAbsolutePath().normalize();
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Import source is not a directory");
        if (Files.isSymbolicLink(source)) throw new IOException("Symbolic-link import roots are not supported");
        MinecraftInstance instance = create(name, minecraftVersion, loader, loaderVersion);
        try {
            copyDirectory(source, directoryFor(instance.id()).resolve("game"));
            return instance;
        } catch (IOException | RuntimeException e) {
            try { repository.delete(instance.id()); } catch (IOException ignored) { }
            throw e;
        }
    }

    public Path directoryFor(String id) throws IOException {
        if (repository instanceof JsonInstanceRepository json) return json.directoryFor(id);
        throw new IOException("Instance repository does not expose a filesystem directory");
    }

    public void delete(String id) throws IOException { repository.delete(id); }

    private void copyDirectory(Path source, Path destination) throws IOException {
        if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) return;
        Path sourceRoot = source.toAbsolutePath().normalize();
        Path destinationRoot = destination.toAbsolutePath().normalize();
        Files.createDirectories(destinationRoot);
        Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (attrs.isSymbolicLink() || Files.isSymbolicLink(dir)) throw new IOException("Symbolic links are not supported during instance copy: " + dir);
                Path target = destinationRoot.resolve(sourceRoot.relativize(dir)).normalize();
                requireInside(target, destinationRoot);
                Files.createDirectories(target);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isSymbolicLink() || Files.isSymbolicLink(file)) throw new IOException("Symbolic links are not supported during instance copy: " + file);
                Path target = destinationRoot.resolve(sourceRoot.relativize(file)).normalize();
                requireInside(target, destinationRoot);
                Files.createDirectories(target.getParent());
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void requireInside(Path target, Path root) throws IOException {
        if (!target.startsWith(root)) throw new IOException("Instance copy escaped destination directory");
    }
}
