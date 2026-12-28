package dev.sleep.process;

import dev.sleep.auth.Account;
import dev.sleep.auth.AccountSession;
import dev.sleep.auth.AuthenticationService;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.java.JavaInstallation;
import dev.sleep.java.JavaManager;
import dev.sleep.loaders.LoaderInstallationService;
import dev.sleep.logging.SensitiveRedactor;
import dev.sleep.logging.SessionLogWriter;
import dev.sleep.minecraft.install.MinecraftInstallListener;
import dev.sleep.minecraft.install.MinecraftInstallation;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

public final class LaunchService implements AutoCloseable {
    private final SleepDirectories dirs;
    private final InstanceService instances;
    private final LoaderInstallationService loaders;
    private final JavaManager javaManager;
    private final AuthenticationService auth;
    private final RuntimeStateService states;
    private final ProcessManager processes = new ProcessManager();
    private final MinecraftCommandBuilder commands = new MinecraftCommandBuilder();
    private final ProcessLogPump logPump = new ProcessLogPump();
    private final ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();

    public LaunchService(
            SleepDirectories dirs,
            InstanceService instances,
            LoaderInstallationService loaders,
            JavaManager javaManager,
            AuthenticationService auth,
            RuntimeStateService states) {
        this.dirs = dirs;
        this.instances = instances;
        this.loaders = loaders;
        this.javaManager = javaManager;
        this.auth = auth;
        this.states = states;
    }

    public CompletableFuture<GameProcess> launch(
            MinecraftInstance requested,
            Account account,
            MinecraftInstallListener installListener,
            BiConsumer<String, String> logs) {
        if (account == null || account.offline()) {
            return CompletableFuture.failedFuture(new IOException("Entre com uma conta Microsoft para jogar."));
        }
        if (processes.get(requested.id()).isPresent()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Instance is already running"));
        }

        return CompletableFuture.supplyAsync(() -> {
            SessionLogWriter writer = null;
            try {
                states.set(requested.id(), RuntimeState.VERIFYING);
                MinecraftInstance instance = instances.findById(requested.id())
                        .orElseThrow(() -> new IOException("Instance not found"));

                MinecraftInstallation installation;
                if (instance.installationState() != InstanceInstallationState.READY) {
                    states.set(instance.id(), RuntimeState.DOWNLOADING);
                    installation = loaders.install(instance, installListener);
                    instance = instances.findById(instance.id()).orElse(instance);
                } else {
                    installation = loaders.resolveInstalled(instance);
                }

                states.set(instance.id(), RuntimeState.PREPARING);
                JavaInstallation java = javaManager.resolve(installation.metadata().javaVersion().majorVersion(), instance.javaExecutableOverride());
                AccountSession session = auth.session(account);
                Path gameDir = dirs.instances().resolve(instance.id()).resolve("game");
                Files.createDirectories(gameDir);
                List<String> command = commands.build(instance, installation, java, LaunchIdentity.from(session), gameDir);

                SensitiveRedactor redactor = new SensitiveRedactor()
                        .addSecret(session.minecraftToken().token());
                Path sessionLog = gameDir.resolve("logs").resolve("sleep-" + System.currentTimeMillis() + ".log");
                writer = new SessionLogWriter(sessionLog, redactor);
                SessionLogWriter finalWriter = writer;
                BiConsumer<String, String> combined = (stream, line) -> {
                    finalWriter.line(stream, line);
                    if (logs != null) logs.accept(stream, redactor.sanitize(line));
                };

                states.set(instance.id(), RuntimeState.LAUNCHING);
                Process process;
                try {
                    process = new ProcessBuilder(command)
                            .directory(gameDir.toFile())
                            .redirectErrorStream(false)
                            .start();
                } catch (IOException startFailure) {
                    writer.close();
                    writer = null;
                    throw startFailure;
                }

                GameProcess game = new GameProcess(instance.id(), process.pid(), process, Instant.now());
                processes.register(game);
                io.submit(() -> logPump.pump(process.getInputStream(), "stdout", combined));
                io.submit(() -> logPump.pump(process.getErrorStream(), "stderr", combined));
                states.set(instance.id(), RuntimeState.RUNNING);

                MinecraftInstance launched = instance;
                process.onExit().thenAcceptAsync(p -> {
                    finalWriter.close();
                    finish(game, launched, p.exitValue());
                }, io);
                return game;
            } catch (Exception e) {
                if (writer != null) writer.close();
                states.set(requested.id(), RuntimeState.ERROR);
                // An authentication/process error does not necessarily corrupt installed files.
                // Only loader/install paths update installationState to ERROR themselves.
                throw new java.util.concurrent.CompletionException(e);
            }
        }, io);
    }

    public CompletableFuture<Void> stop(String instanceId) {
        return CompletableFuture.runAsync(() -> processes.get(instanceId).ifPresent(game -> {
            game.process().destroy();
            try {
                if (!game.process().waitFor(10, TimeUnit.SECONDS)) game.process().destroyForcibly();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }), io);
    }

    public boolean running(String instanceId) {
        return processes.get(instanceId).isPresent();
    }

    private void finish(GameProcess game, MinecraftInstance instance, int exit) {
        processes.remove(game.instanceId());
        long seconds = Math.max(0, Duration.between(game.startedAt(), Instant.now()).toSeconds());
        try {
            instances.save(instance.withLastPlayed(Instant.now(), seconds));
        } catch (IOException ignored) { }
        states.set(game.instanceId(), exit == 0 ? RuntimeState.STOPPED : RuntimeState.ERROR);
    }

    @Override
    public void close() {
        io.shutdownNow();
    }
}
