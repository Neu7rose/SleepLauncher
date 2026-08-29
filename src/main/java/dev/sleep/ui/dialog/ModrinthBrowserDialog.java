package dev.sleep.ui.dialog;

import dev.sleep.SleepServices;
import dev.sleep.download.DownloadListener;
import dev.sleep.download.DownloadProgress;
import dev.sleep.download.DownloadState;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.mods.modrinth.ModrinthContentType;
import dev.sleep.mods.modrinth.ModrinthInstallPlan;
import dev.sleep.mods.modrinth.ModrinthProject;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ModrinthBrowserDialog {
    private ModrinthBrowserDialog() { }

    public static void show(
            Node owner,
            SleepServices services,
            MinecraftInstance instance,
            ModrinthContentType contentType,
            Runnable onInstalled) {
        if (contentType == ModrinthContentType.MOD && instance.loader() == LoaderType.VANILLA) {
            SleepDialogs.info(owner, "Loader necessário", "Mods precisam de Fabric, Quilt, Forge ou NeoForge nesta integração.");
            return;
        }

        StackPane host = findModalHost(owner);
        if (host == null) {
            SleepDialogs.error(owner, "Não foi possível abrir o Modrinth", "A janela principal do Sleep não está disponível.");
            return;
        }

        ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();
        VBox results = new VBox(8);
        results.getStyleClass().add("sleep-modrinth-results");

        Label eyebrow = label("MODRINTH", "sleep-eyebrow");
        Label title = label(titleFor(contentType), "sleep-dialog-title");
        Label compatibility = label(compatibilityText(instance, contentType), "sleep-secondary");

        TextField query = new TextField();
        query.setPromptText(promptFor(contentType));
        query.getStyleClass().add("sleep-field");
        HBox.setHgrow(query, Priority.ALWAYS);
        Button search = button("Buscar", true);
        HBox searchRow = new HBox(9, query, search);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        Label section = label("POPULARES", "sleep-modrinth-section-title");
        ScrollPane scroll = new ScrollPane(results);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.getStyleClass().add("sleep-modrinth-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button close = button("Fechar", false);
        Region actionSpacer = new Region();
        HBox.setHgrow(actionSpacer, Priority.ALWAYS);
        HBox actions = new HBox(8, actionSpacer, close);
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox card = new VBox(12, eyebrow, title, compatibility, searchRow, section, scroll, actions);
        card.getStyleClass().add("sleep-browser-card");
        card.setMinWidth(680);
        card.setPrefWidth(680);
        card.setMaxWidth(760);
        card.setMinHeight(520);
        card.setPrefHeight(590);
        card.setMaxHeight(640);

        StackPane overlay = new StackPane(card);
        overlay.getStyleClass().addAll("sleep-modal-overlay", "sleep-browser-overlay");
        overlay.setAlignment(Pos.CENTER);
        overlay.setPickOnBounds(true);

        Runnable closeBrowser = () -> {
            host.getChildren().remove(overlay);
            io.shutdownNow();
        };
        close.setOnAction(e -> closeBrowser.run());
        overlay.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                closeBrowser.run();
                e.consume();
            }
        });

        Runnable popular = () -> loadProjects(
                "", true, section, search, results, services, instance, contentType, io, onInstalled);
        Runnable doSearch = () -> {
            String text = query.getText() == null ? "" : query.getText().trim();
            if (text.isBlank()) {
                popular.run();
            } else {
                loadProjects(text, false, section, search, results, services, instance, contentType, io, onInstalled);
            }
        };
        search.setOnAction(e -> doSearch.run());
        query.setOnAction(e -> doSearch.run());

        host.getChildren().add(overlay);
        overlay.requestFocus();
        popular.run();
    }

    private static void loadProjects(
            String query,
            boolean popular,
            Label section,
            Button search,
            VBox results,
            SleepServices services,
            MinecraftInstance instance,
            ModrinthContentType contentType,
            ExecutorService io,
            Runnable onInstalled) {
        search.setDisable(true);
        search.setText("Buscando…");
        section.setText(popular ? "POPULARES" : "RESULTADOS");
        results.getChildren().setAll(label(popular ? "Carregando populares…" : "Consultando Modrinth…", "sleep-secondary"));
        io.submit(() -> {
            try {
                List<ModrinthProject> found = popular
                        ? services.modrinth().popularProjects(instance.minecraftVersion(), instance.loader(), contentType)
                        : services.modrinth().searchProjects(query, instance.minecraftVersion(), instance.loader(), contentType, false);
                Platform.runLater(() -> {
                    search.setDisable(false);
                    search.setText("Buscar");
                    renderResults(results, found, services, instance, contentType, io, onInstalled);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    search.setDisable(false);
                    search.setText("Buscar");
                    results.getChildren().setAll(label("Não foi possível consultar o Modrinth.", "sleep-error-text"));
                    SleepDialogs.error(results, "Falha ao consultar Modrinth", message(ex));
                });
            }
        });
    }

    private static void renderResults(
            VBox results,
            List<ModrinthProject> projects,
            SleepServices services,
            MinecraftInstance instance,
            ModrinthContentType contentType,
            ExecutorService io,
            Runnable onInstalled) {
        results.getChildren().clear();
        if (projects.isEmpty()) {
            results.getChildren().add(label("Nenhum conteúdo compatível encontrado.", "sleep-secondary"));
            return;
        }
        for (ModrinthProject project : projects) {
            Label name = label(project.title(), "sleep-instance-name");
            String author = project.author() == null || project.author().isBlank() ? "Modrinth" : project.author();
            Label meta = label(author + " · " + formatDownloads(project.downloads()) + " downloads", "sleep-form-hint");
            Label description = label(project.description(), "sleep-secondary");
            description.setMaxWidth(475);
            VBox info = new VBox(3, name, meta, description);
            HBox.setHgrow(info, Priority.ALWAYS);

            Button install = button("Instalar", false);
            install.setOnAction(e -> prepareInstall(install, project, services, instance, contentType, io, onInstalled));
            HBox row = new HBox(12, info, install);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("sleep-modrinth-result");
            results.getChildren().add(row);
        }
    }

    private static void prepareInstall(
            Button button,
            ModrinthProject project,
            SleepServices services,
            MinecraftInstance instance,
            ModrinthContentType contentType,
            ExecutorService io,
            Runnable onInstalled) {
        button.setDisable(true);
        button.setText("Verificando…");
        io.submit(() -> {
            try {
                ModrinthInstallPlan plan = services.modrinthInstaller().prepareLatest(instance, project, contentType);
                Platform.runLater(() -> {
                    if (!plan.requiredDependencies().isEmpty()) {
                        StringBuilder text = new StringBuilder("O Sleep também precisa instalar as dependências obrigatórias:\n\n");
                        for (var dependency : plan.requiredDependencies()) {
                            text.append("• ").append(dependency.project().title()).append('\n');
                        }
                        if (!plan.optionalDependencies().isEmpty()) {
                            text.append("\nDependências opcionais não serão instaladas automaticamente.");
                        }
                        SleepDialogs.confirmAsync(
                                button,
                                "Instalar " + project.title() + " e dependências?",
                                text.toString().strip(),
                                "Instalar tudo",
                                accepted -> {
                                    if (!accepted) {
                                        button.setDisable(false);
                                        button.setText("Instalar");
                                        return;
                                    }
                                    installPlan(button, project, plan, services, instance, io, onInstalled);
                                });
                        return;
                    }
                    installPlan(button, project, plan, services, instance, io, onInstalled);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Tentar novamente");
                    SleepDialogs.error(button, "Não foi possível preparar " + project.title(), message(ex));
                });
            }
        });
    }

    private static void installPlan(
            Button button,
            ModrinthProject project,
            ModrinthInstallPlan plan,
            SleepServices services,
            MinecraftInstance instance,
            ExecutorService io,
            Runnable onInstalled) {
        button.setDisable(true);
        button.setText("Preparando…");
        io.submit(() -> {
            try {
                services.modrinthInstaller().installPlan(instance, plan, new DownloadListener() {
                    @Override public void onState(DownloadState state) {
                        Platform.runLater(() -> button.setText(switch (state) {
                            case QUEUED, CONNECTING -> "Preparando…";
                            case DOWNLOADING -> "Baixando…";
                            case VERIFYING -> "Verificando…";
                            case COMPLETED -> "Instalado";
                            case CANCELLED -> "Cancelado";
                            case FAILED -> "Erro";
                        }));
                    }
                    @Override public void onProgress(DownloadProgress progress) { }
                });
                Platform.runLater(() -> {
                    button.setText("Instalado");
                    if (onInstalled != null) onInstalled.run();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Tentar novamente");
                    SleepDialogs.error(button, "Não foi possível instalar " + project.title(), message(ex));
                });
            }
        });
    }

    private static StackPane findModalHost(Node owner) {
        if (owner == null || owner.getScene() == null) return null;
        Parent sceneRoot = owner.getScene().getRoot();
        if (sceneRoot instanceof StackPane stack && stack.getStyleClass().contains("sleep-window-root")) return stack;
        return null;
    }

    private static String titleFor(ModrinthContentType type) {
        return switch (type) {
            case MOD -> "Explorar mods";
            case RESOURCE_PACK -> "Explorar resource packs";
            case SHADER -> "Explorar shaders";
        };
    }

    private static String promptFor(ModrinthContentType type) {
        return switch (type) {
            case MOD -> "Buscar Sodium, Iris, JourneyMap…";
            case RESOURCE_PACK -> "Buscar Faithful, Fresh Animations…";
            case SHADER -> "Buscar Complementary, BSL…";
        };
    }

    private static String compatibilityText(MinecraftInstance instance, ModrinthContentType type) {
        if (type == ModrinthContentType.MOD) {
            return "Minecraft " + instance.minecraftVersion() + " · " + instance.loader().displayName();
        }
        return "Minecraft " + instance.minecraftVersion() + " · conteúdo compatível";
    }

    private static Label label(String text, String css) {
        Label label = new Label(text == null ? "" : text);
        label.getStyleClass().add(css);
        label.setWrapText(true);
        return label;
    }

    private static Button button(String text, boolean primary) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-button", primary ? "sleep-button-primary" : "sleep-button-ghost");
        return button;
    }

    private static String formatDownloads(long value) {
        if (value >= 1_000_000) return String.format(java.util.Locale.ROOT, "%.1fM", value / 1_000_000.0);
        if (value >= 1_000) return String.format(java.util.Locale.ROOT, "%.1fk", value / 1_000.0);
        return Long.toString(value);
    }

    private static String message(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
