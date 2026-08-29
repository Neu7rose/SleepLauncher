package dev.sleep.discord;

import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.process.RuntimeState;
import dev.sleep.process.RuntimeStateService;
import dev.sleep.settings.LauncherSettings;
import dev.sleep.settings.SettingsService;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class DiscordRichPresenceService implements AutoCloseable {
    private static final String DEFAULT_CLIENT_ID = "1543135584522870904";
    private final SettingsService settings;
    private final InstanceService instances;
    private final RuntimeStateService runtimeStates;
    private final ExecutorService io = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("sleep-discord-rpc").factory());
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ScheduledExecutorService reconnect = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon(true).name("sleep-discord-rpc-reconnect").factory());
    private final String clientId;
    private final String largeImageKey;
    private final Consumer<LauncherSettings> settingsListener = ignored -> requestUpdate();
    private final BiConsumer<String, RuntimeState> runtimeListener = this::runtimeChanged;

    private volatile DiscordIpcClient client;
    private volatile String runningInstanceId;
    private volatile Instant runningSince;

    public DiscordRichPresenceService(SettingsService settings, InstanceService instances, RuntimeStateService runtimeStates) {
        this.settings = Objects.requireNonNull(settings);
        this.instances = Objects.requireNonNull(instances);
        this.runtimeStates = Objects.requireNonNull(runtimeStates);
        String configuredClientId = configuration("sleep.discordClientId", "SLEEP_DISCORD_CLIENT_ID");
        this.clientId = configuredClientId == null ? DEFAULT_CLIENT_ID : configuredClientId;
        this.largeImageKey = configuration("sleep.discordLargeImage", "SLEEP_DISCORD_LARGE_IMAGE");
    }

    public void start() {
        settings.addListener(settingsListener);
        runtimeStates.addListener(runtimeListener);
        requestUpdate();
        reconnect.scheduleAtFixedRate(this::requestUpdate, 30, 30, TimeUnit.SECONDS);
    }

    public boolean configured() {
        return clientId != null && clientId.matches("\\d{15,22}");
    }

    public String clientId() {
        return clientId;
    }

    public void refresh() {
        requestUpdate();
    }

    private void runtimeChanged(String instanceId, RuntimeState state) {
        if (state == RuntimeState.RUNNING) {
            if (!instanceId.equals(runningInstanceId)) {
                runningInstanceId = instanceId;
                runningSince = Instant.now();
            }
        } else if (instanceId.equals(runningInstanceId)
                && (state == RuntimeState.STOPPED || state == RuntimeState.ERROR)) {
            runningInstanceId = null;
            runningSince = null;
        }
        requestUpdate();
    }

    private void requestUpdate() {
        if (closed.get()) return;
        io.submit(this::updateSafely);
    }

    private void updateSafely() {
        if (closed.get()) return;
        try {
            if (!Boolean.TRUE.equals(settings.current().richPresenceEnabled()) || !configured()) {
                disconnect();
                return;
            }

            DiscordIpcClient active = client;
            if (active == null || !active.isConnected()) {
                active = new DiscordIpcClient(clientId);
                active.connect();
                client = active;
            }
            active.setActivity(createActivity());
        } catch (Exception ignored) {
            // Discord may be closed or restarting. Presence must never affect the launcher.
            disconnect();
        }
    }

    private DiscordActivity createActivity() throws Exception {
        String running = runningInstanceId;
        if (running != null) {
            MinecraftInstance instance = instances.findById(running).orElse(null);
            if (instance != null) {
                String loader = instance.loader().displayName();
                return new DiscordActivity(
                        "Jogando Minecraft",
                        instance.minecraftVersion() + " · " + loader,
                        runningSince == null ? Instant.now() : runningSince,
                        largeImageKey,
                        "Sleep Launcher"
                );
            }
        }

        return new DiscordActivity(
                "No launcher",
                null,
                null,
                largeImageKey,
                "Sleep Launcher"
        );
    }

    private void disconnect() {
        DiscordIpcClient current = client;
        client = null;
        if (current != null) current.close();
    }

    private static String configuration(String property, String environment) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) value = System.getenv(environment);
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        settings.removeListener(settingsListener);
        runtimeStates.removeListener(runtimeListener);
        disconnect();
        reconnect.shutdownNow();
        io.shutdownNow();
    }
}
