package dev.sleep.update;

import dev.sleep.BuildInfo;
import dev.sleep.SleepServices;
import dev.sleep.download.*;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateDialog {
    private static final AtomicBoolean checking = new AtomicBoolean();
    private static UpdateDialog open;
    private final Stage dialog = new Stage();
    private final Label status = new Label("Consultando versão estável…");
    private final ProgressBar progress = new ProgressBar();
    private final Button action = new Button("Verificar agora");
    private final CheckBox automatic = new CheckBox("Verificar ao abrir");
    private final TextArea notes = new TextArea();
    private final SleepServices services;
    private boolean installing;

    private UpdateDialog(Window owner, SleepServices services) {
        this.services = services;
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle("Sleep Launcher • Atualizações");
        action.setDisable(true);
        status.setWrapText(true);
        status.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        progress.setMaxWidth(Double.MAX_VALUE);
        automatic.setStyle("-fx-text-fill: #c0c2ce;");
        var flag = services.directories().update().resolve("manual-only");
        automatic.setSelected(!Files.exists(flag));
        automatic.setOnAction(e -> {
            try {
                if (automatic.isSelected()) Files.deleteIfExists(flag);
                else Files.writeString(flag, "manual");
            } catch (IOException error) {
                automatic.setSelected(!Files.exists(flag));
                status.setText("Não foi possível salvar a preferência.");
            }
        });
        notes.setEditable(false);
        notes.setWrapText(true);
        notes.setPrefRowCount(3);
        notes.setText("Versão instalada • " + BuildInfo.VERSION);
        action.setMaxWidth(Double.MAX_VALUE);
        action.setStyle("-fx-background-color: #a5a9ff; -fx-text-fill: #141519; -fx-font-weight: bold;");
        var layout = new VBox(12, status, progress, notes, automatic, action);
        layout.setPadding(new Insets(18));
        layout.setStyle("-fx-background-color: #141519; -fx-base: #202126; -fx-accent: #a5a9ff;");
        dialog.setScene(new Scene(layout, 385, 265));
        dialog.setResizable(false);
        dialog.setOnHidden(e -> open = null);
        dialog.setOnCloseRequest(e -> { if (installing) e.consume(); });
        dialog.show();
    }

    public static void onStartup(Window owner, SleepServices services) {
        if (services.updates().enabled() && !Files.exists(services.directories().update().resolve("manual-only"))) {
            check(owner, services);
        }
    }

    public static void show(Window owner, SleepServices services) {
        if (open != null) {
            open.dialog.toFront();
            return;
        }
        open = new UpdateDialog(owner, services);
        if (!services.updates().enabled()) {
            open.progress.setProgress(0);
            open.status.setText("Esta compilação não inclui a chave de atualização.");
            open.automatic.setDisable(true);
            return;
        }
        check(owner, services);
    }

    private static void check(Window owner, SleepServices services) {
        if (!checking.compareAndSet(false, true)) return;
        Thread.startVirtualThread(() -> {
            try {
                var manifest = services.updates().check().orElseThrow();
                var state = new UpdateChecker().check(BuildInfo.VERSION, manifest);
                Platform.runLater(() -> {
                    checking.set(false);
                    if (state == UpdateChecker.State.UP_TO_DATE) {
                        if (open != null) open.finish("Você está na versão mais recente.");
                    } else if (owner.isShowing()) {
                        if (open == null) open = new UpdateDialog(owner, services);
                        open.offer(manifest);
                    }
                });
            } catch (Exception failure) {
                Platform.runLater(() -> {
                    checking.set(false);
                    if (open != null) open.finish("Não foi possível obter uma versão estável assinada.");
                });
            }
        });
    }

    private void finish(String message) {
        progress.setProgress(0);
        status.setText(message);
        action.setText("Fechar");
        action.setDisable(false);
        action.setOnAction(e -> dialog.close());
    }

    private void offer(UpdateManifest manifest) {
        progress.setProgress(0);
        status.setText("%s → %s  •  %.1f MB".formatted(BuildInfo.VERSION, manifest.version(),
                manifest.packageInfo().size() / 1048576.0));
        notes.setText(manifest.changelog());
        action.setDisable(false);
        action.setText("Baixar, fechar e abrir o instalador");
        action.setOnAction(e -> {
            installing = true;
            action.setDisable(true);
            action.setText("Preparando atualização…");
            Thread.startVirtualThread(() -> install(manifest));
        });
    }

    private void install(UpdateManifest manifest) {
        var lockFile = services.directories().update().resolve("install.lock");
        try (var file = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = file.tryLock()) {
            if (lock == null) throw new IOException("Another installation is active");
            for (var instance : services.instances().findAll()) {
                switch (services.runtimeStates().state(instance.id())) {
                    case STOPPED, READY, ERROR -> { }
                    default -> {
                        failed("Finalize o jogo e os downloads antes de atualizar.");
                        return;
                    }
                }
            }
            var installer = services.updates().download(manifest, new DownloadListener() {
                @Override public void onProgress(DownloadProgress p) {
                    Platform.runLater(() -> {
                        progress.setProgress(p.fraction());
                        status.setText("%.0f%%  •  %.1f MB/s".formatted(p.fraction() * 100, p.bytesPerSecond() / 1048576.0));
                    });
                }
            }).completion().get().file();
            if (Files.isSymbolicLink(installer) || Files.size(installer) != manifest.packageInfo().size()
                    || !new ChecksumVerifier().verify(installer, new Checksum(ChecksumAlgorithm.SHA256,
                    manifest.packageInfo().sha256()))) throw new IOException("Invalid package");
            new ProcessBuilder(installer.toAbsolutePath().toString()).directory(installer.getParent().toFile()).start();
            Platform.runLater(Platform::exit);
        } catch (Exception failure) {
            failed("Falha ao atualizar. A instalação atual foi preservada.");
        }
    }

    private void failed(String message) {
        Platform.runLater(() -> {
            installing = false;
            finish(message);
        });
    }
}
