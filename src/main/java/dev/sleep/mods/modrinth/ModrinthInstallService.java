package dev.sleep.mods.modrinth;

import dev.sleep.download.*;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.service.InstanceService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModrinthInstallService {
    private final ModrinthClient client;
    private final DownloadManager downloads;
    private final InstanceService instances;

    public ModrinthInstallService(ModrinthClient client, DownloadManager downloads, InstanceService instances) {
        this.client = client;
        this.downloads = downloads;
        this.instances = instances;
    }

    public void installLatest(MinecraftInstance instance, ModrinthProject project, DownloadListener listener)
            throws IOException, InterruptedException {
        ModrinthInstallPlan plan = prepareLatest(instance, project, ModrinthContentType.MOD);
        installPlan(instance, plan, listener);
    }

    public ModrinthInstallPlan prepareLatest(
            MinecraftInstance instance,
            ModrinthProject project,
            ModrinthContentType contentType) throws IOException, InterruptedException {
        List<ModrinthVersion> versions = client.projectVersions(
                project.id(), instance.minecraftVersion(), instance.loader(), contentType);
        if (versions.isEmpty()) {
            throw new IOException("Este " + contentType.singularName() + " não possui uma versão compatível com Minecraft "
                    + instance.minecraftVersion() + ".");
        }

        ModrinthInstallEntry primary = new ModrinthInstallEntry(project, versions.getFirst());
        if (contentType != ModrinthContentType.MOD) {
            return new ModrinthInstallPlan(contentType, primary, List.of(), List.of());
        }

        List<ModrinthInstallEntry> required = new ArrayList<>();
        List<ModrinthInstallEntry> optional = new ArrayList<>();
        Set<String> requiredProjects = new HashSet<>();
        Set<String> optionalProjects = new HashSet<>();
        requiredProjects.add(primary.project().id());
        collectDependencies(instance, primary.version(), required, optional, requiredProjects, optionalProjects);
        return new ModrinthInstallPlan(contentType, primary, required, optional);
    }

    private void collectDependencies(
            MinecraftInstance instance,
            ModrinthVersion source,
            List<ModrinthInstallEntry> required,
            List<ModrinthInstallEntry> optional,
            Set<String> requiredProjects,
            Set<String> optionalProjects) throws IOException, InterruptedException {
        for (ModrinthDependency dependency : source.dependencies()) {
            if (!"required".equalsIgnoreCase(dependency.type()) && !"optional".equalsIgnoreCase(dependency.type())) continue;
            ModrinthVersion version = resolveDependencyVersion(instance, dependency);
            if (version == null) continue;
            ModrinthProject project = client.project(version.projectId());
            ModrinthInstallEntry entry = new ModrinthInstallEntry(project, version);
            if ("required".equalsIgnoreCase(dependency.type())) {
                if (!requiredProjects.add(project.id())) continue;
                optional.removeIf(candidate -> candidate.project().id().equals(project.id()));
                optionalProjects.remove(project.id());
                collectDependencies(instance, version, required, optional, requiredProjects, optionalProjects);
                required.add(entry);
            } else if (!requiredProjects.contains(project.id()) && optionalProjects.add(project.id())) {
                optional.add(entry);
            }
        }
    }

    private ModrinthVersion resolveDependencyVersion(MinecraftInstance instance, ModrinthDependency dependency)
            throws IOException, InterruptedException {
        if (dependency.versionId() != null) return client.version(dependency.versionId());
        if (dependency.projectId() == null) return null;
        List<ModrinthVersion> candidates = client.projectVersions(
                dependency.projectId(), instance.minecraftVersion(), instance.loader(), ModrinthContentType.MOD);
        return candidates.isEmpty() ? null : candidates.getFirst();
    }

    public void installPlan(MinecraftInstance instance, ModrinthInstallPlan plan, DownloadListener listener)
            throws IOException, InterruptedException {
        for (ModrinthInstallEntry dependency : plan.requiredDependencies()) {
            installEntry(instance, dependency, plan.contentType(), listener);
        }
        installEntry(instance, plan.primary(), plan.contentType(), listener);
    }

    private void installEntry(
            MinecraftInstance instance,
            ModrinthInstallEntry entry,
            ModrinthContentType contentType,
            DownloadListener listener) throws IOException, InterruptedException {
        ModrinthFile file = entry.version().primaryFile();
        if (file == null) throw new IOException("A versão selecionada não possui arquivo instalável.");
        if (!"cdn.modrinth.com".equalsIgnoreCase(file.uri().getHost())) {
            throw new IOException("Host de download Modrinth inesperado: " + file.uri().getHost());
        }

        Path target = instances.directoryFor(instance.id()).resolve("game").resolve(contentType.directoryName());
        Files.createDirectories(target);
        Path destination = safeDestination(target, file.filename());
        DownloadRequest request = new DownloadRequest(
                file.uri(), destination,
                file.size() >= 0 ? file.size() : null,
                new Checksum(ChecksumAlgorithm.SHA1, file.sha1()),
                Duration.ofSeconds(60)
        );
        downloads.downloadBlocking(request, listener);
    }

    private Path safeDestination(Path root, String filename) throws IOException {
        if (filename == null || filename.isBlank() || filename.contains("/") || filename.contains("\\")) {
            throw new IOException("Nome de arquivo Modrinth inválido.");
        }
        Path normalizedRoot = root.toAbsolutePath().normalize();
        Path destination = normalizedRoot.resolve(filename).normalize();
        if (!destination.startsWith(normalizedRoot)) throw new IOException("Arquivo tentou sair da pasta da instância.");
        return destination;
    }
}
