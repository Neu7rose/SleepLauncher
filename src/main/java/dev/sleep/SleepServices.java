package dev.sleep;

import com.sun.jna.Platform;
import dev.sleep.auth.AuthenticationService;
import dev.sleep.download.DownloadManager;
import dev.sleep.discord.DiscordRichPresenceService;
import dev.sleep.diagnostics.DiagnosticsExporter;
import dev.sleep.update.UpdateConfiguration;
import dev.sleep.update.UpdateService;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.instances.storage.JsonInstanceRepository;
import dev.sleep.java.JavaManager;
import dev.sleep.loaders.LoaderInstallationService;
import dev.sleep.minecraft.install.MinecraftInstaller;
import dev.sleep.mods.modrinth.ModrinthClient;
import dev.sleep.mods.modrinth.ModrinthInstallService;
import dev.sleep.process.LaunchService;
import dev.sleep.process.RuntimeStateService;
import dev.sleep.security.CredentialStore;
import dev.sleep.security.InMemoryCredentialStore;
import dev.sleep.security.WindowsDpapiCredentialStore;
import dev.sleep.settings.SettingsRepository;
import dev.sleep.settings.SettingsService;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;

public final class SleepServices implements AutoCloseable {
    private final SleepDirectories directories;
    private final SettingsService settings;
    private final InstanceService instances;
    private final DownloadManager downloads;
    private final JavaManager javaManager;
    private final MinecraftInstaller minecraft;
    private final LoaderInstallationService loaders;
    private final AuthenticationService authentication;
    private final RuntimeStateService runtimeStates;
    private final LaunchService launch;
    private final DiagnosticsExporter diagnostics;
    private final UpdateService updates;
    private final ModrinthClient modrinth;
    private final ModrinthInstallService modrinthInstaller;
    private final DiscordRichPresenceService richPresence;
    private final Thread prewarmThread;

    public SleepServices() throws IOException {
        directories = SleepDirectories.resolve();
        directories.createRequiredDirectories();
        settings = new SettingsService(new SettingsRepository(directories.config()));
        instances = new InstanceService(new JsonInstanceRepository(directories.instances()));
        downloads = new DownloadManager(settings.current().maximumConcurrentDownloads());
        javaManager = new JavaManager(directories, downloads);
        minecraft = new MinecraftInstaller(directories, downloads, instances);
        loaders = new LoaderInstallationService(directories, downloads, minecraft, javaManager, instances);
        CredentialStore credentialStore = Platform.isWindows()
                ? new WindowsDpapiCredentialStore(directories.config().resolve("credentials"))
                : new InMemoryCredentialStore();
        authentication = new AuthenticationService(directories, credentialStore);
        runtimeStates = new RuntimeStateService();
        launch = new LaunchService(directories, instances, loaders, javaManager, authentication, runtimeStates);
        diagnostics = new DiagnosticsExporter(directories, instances, javaManager);
        updates = new UpdateService(UpdateConfiguration.disabled(), directories, downloads);
        modrinth = new ModrinthClient();
        modrinthInstaller = new ModrinthInstallService(modrinth, downloads, instances);
        richPresence = new DiscordRichPresenceService(settings, instances, runtimeStates);
        richPresence.start();
        prewarmThread = Thread.ofVirtual().name("sleep-launch-prewarm").start(() -> {
            try {
                String selected = settings.current().selectedInstanceId();
                if (selected != null && !selected.isBlank()) {
                    instances.findById(selected).ifPresent(loaders::warmup);
                }
            } catch (Exception ignored) { }
        });
    }

    public SleepDirectories directories() { return directories; }
    public SettingsService settings() { return settings; }
    public InstanceService instances() { return instances; }
    public DownloadManager downloads() { return downloads; }
    public JavaManager javaManager() { return javaManager; }
    public MinecraftInstaller minecraft() { return minecraft; }
    public LoaderInstallationService loaders() { return loaders; }
    public AuthenticationService authentication() { return authentication; }
    public RuntimeStateService runtimeStates() { return runtimeStates; }
    public LaunchService launch() { return launch; }
    public DiagnosticsExporter diagnostics() { return diagnostics; }
    public UpdateService updates() { return updates; }
    public ModrinthClient modrinth() { return modrinth; }
    public ModrinthInstallService modrinthInstaller() { return modrinthInstaller; }
    public DiscordRichPresenceService richPresence() { return richPresence; }

    @Override
    public void close() {
        prewarmThread.interrupt();
        richPresence.close();
        launch.close();
        downloads.close();
    }
}
