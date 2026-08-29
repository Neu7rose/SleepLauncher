package dev.sleep.ui.pages;

import dev.sleep.SleepServices;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.minecraft.install.MinecraftInstallListener;
import dev.sleep.ui.dialog.SleepDialogs;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class InstancesPage implements AutoCloseable {
    private final VBox root = new VBox(22);
    private final VBox list = new VBox(8);
    private final SleepServices services;
    private final ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();
    private final ConcurrentHashMap<String, InstallProgress> installationProgress = new ConcurrentHashMap<>();

    public InstancesPage(SleepServices services) {
        this.services = services;
        root.getStyleClass().add("sleep-page");

        Label eyebrow = label("INSTÂNCIAS", "sleep-eyebrow");
        Label title = label("Suas instalações", "sleep-title");
        Label subtitle = label("Cada instância mantém mundos, mods, configurações e logs separados.", "sleep-secondary");

        Button importButton = button("Importar pasta", false);
        importButton.setOnAction(e -> importDialog());
        Button create = button("Nova instância", true);
        create.setOnAction(e -> createDialog(null));

        VBox heading = new VBox(5, title, subtitle);
        HBox.setHgrow(heading, Priority.ALWAYS);
        HBox header = new HBox(10, heading, importButton, create);
        header.setAlignment(Pos.BOTTOM_LEFT);
        header.getStyleClass().add("sleep-page-header");

        list.getStyleClass().add("sleep-instance-list");
        ScrollPane listScroll = new ScrollPane(list);
        listScroll.setFitToWidth(true);
        listScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        listScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        listScroll.getStyleClass().add("sleep-page-scroll");
        VBox.setVgrow(listScroll, Priority.ALWAYS);
        root.getChildren().addAll(eyebrow, header, listScroll);
        refresh();
    }

    public Node root() {
        return root;
    }

    public void refresh() {
        list.getChildren().clear();
        try {
            List<MinecraftInstance> all = services.instances().findAll();
            if (all.isEmpty()) {
                VBox empty = new VBox(7,
                        label("Nenhuma instância ainda", "sleep-empty-title"),
                        label("Crie uma instalação nova ou importe uma pasta existente do Minecraft.", "sleep-secondary"));
                empty.getStyleClass().add("sleep-empty-state");
                list.getChildren().add(empty);
                return;
            }

            String selected = services.settings().current().selectedInstanceId();
            for (MinecraftInstance instance : all) {
                list.getChildren().add(row(instance, instance.id().equals(selected)));
            }
        } catch (Exception e) {
            list.getChildren().add(label("Erro ao carregar instâncias: " + message(e), "sleep-error-text"));
        }
    }

    private Node row(MinecraftInstance instance, boolean selected) {
        VBox info = new VBox(4);
        Label name = label((instance.favorite() ? "★  " : "") + instance.name(), "sleep-instance-name");
        Label details = label(instanceDetails(instance), "sleep-secondary");
        info.getChildren().addAll(name, details);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label status = label(statusText(instance.installationState()), "sleep-status-pill");
        status.getStyleClass().add(statusClass(instance.installationState()));

        InstallProgress progress = installationProgress.get(instance.id());
        Button install = button(installButtonText(instance, progress), false);
        install.getStyleClass().add("sleep-install-button");
        boolean busy = switch (instance.installationState()) {
            case VERIFYING, DOWNLOADING, INSTALLING -> true;
            default -> progress != null;
        };
        install.setDisable(busy);
        install.setOnAction(e -> install(instance, install));

        Button actions = new Button("•••");
        actions.getStyleClass().add("sleep-icon-button");
        actions.setFocusTraversable(false);
        actions.setAccessibleText("Ações da instância");

        ContextMenu menu = createActionsMenu(instance, selected);
        actions.setOnAction(e -> {
            if (menu.isShowing()) menu.hide();
            else menu.show(actions, Side.BOTTOM, 0, 6);
        });

        HBox row = new HBox(12, info, status, install, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("sleep-instance-item");
        if (selected) row.getStyleClass().add("sleep-instance-item-selected");
        row.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) select(instance);
        });
        return row;
    }

    private ContextMenu createActionsMenu(MinecraftInstance instance, boolean selected) {
        MenuItem select = new MenuItem(selected ? "Instância selecionada" : "Selecionar");
        select.setDisable(selected);
        select.setOnAction(e -> select(instance));

        MenuItem edit = new MenuItem("Editar instância");
        edit.setOnAction(e -> editDialog(instance));

        MenuItem duplicate = new MenuItem("Duplicar");
        duplicate.setOnAction(e -> duplicateDialog(instance));

        MenuItem favorite = new MenuItem(instance.favorite() ? "Remover dos favoritos" : "Favoritar");
        favorite.setOnAction(e -> toggleFavorite(instance));

        MenuItem folder = new MenuItem("Abrir pasta");
        folder.setOnAction(e -> openFolder(instance));

        MenuItem delete = new MenuItem("Excluir");
        delete.getStyleClass().add("sleep-menu-danger");
        delete.setOnAction(e -> delete(instance));

        return new ContextMenu(select, edit, duplicate, favorite, folder, new SeparatorMenuItem(), delete);
    }

    private String instanceDetails(MinecraftInstance instance) {
        String loader = instance.loader().displayName()
                + (instance.loaderVersion() == null ? "" : " " + instance.loaderVersion());
        String playtime = instance.playTimeSeconds() > 0 ? " · " + formatPlaytime(instance.playTimeSeconds()) : "";
        return "Minecraft " + instance.minecraftVersion() + " · " + loader + playtime;
    }

    private String statusText(InstanceInstallationState state) {
        return switch (state) {
            case NOT_INSTALLED -> "Não instalada";
            case VERIFYING -> "Verificando";
            case DOWNLOADING -> "Baixando";
            case INSTALLING -> "Instalando";
            case READY -> "Pronta";
            case ERROR -> "Erro";
        };
    }

    private String statusClass(InstanceInstallationState state) {
        return switch (state) {
            case READY -> "sleep-status-ready";
            case ERROR -> "sleep-status-error";
            case VERIFYING, DOWNLOADING, INSTALLING -> "sleep-status-working";
            case NOT_INSTALLED -> "sleep-status-idle";
        };
    }

    private String installButtonText(MinecraftInstance instance, InstallProgress progress) {
        if (progress != null) {
            if (progress.percent() != null) return progress.percent() + "%";
            if (progress.stage() != null && !progress.stage().isBlank()) return "Instalando…";
        }
        return instance.installationState() == InstanceInstallationState.READY ? "Reparar" : "Instalar";
    }

    private void select(MinecraftInstance instance) {
        try {
            services.settings().selectInstance(instance.id());
            Thread.ofVirtual().name("sleep-instance-prewarm").start(() -> services.loaders().warmup(instance));
            refresh();
        } catch (IOException e) {
            error("Falha ao selecionar", message(e));
        }
    }

    private void install(MinecraftInstance instance, Button button) {
        if (button != null) {
            button.setDisable(true);
            button.setText("Preparando…");
        }
        installationProgress.put(instance.id(), new InstallProgress("Preparando", null));
        refresh();

        io.submit(() -> {
            try {
                services.loaders().install(instance, new MinecraftInstallListener() {
                    private long lastPercent = -1;

                    @Override
                    public void onStage(String stage) {
                        installationProgress.put(instance.id(), new InstallProgress(stage, null));
                        Platform.runLater(InstancesPage.this::refresh);
                    }

                    @Override
                    public void onFileProgress(String name, long downloaded, Long total) {
                        if (total == null || total <= 0) return;
                        long percent = Math.min(100, Math.max(0, downloaded * 100 / total));
                        if (percent == lastPercent) return;
                        lastPercent = percent;
                        installationProgress.put(instance.id(), new InstallProgress(name, percent));
                        if (percent % 5 == 0 || percent == 100) {
                            Platform.runLater(InstancesPage.this::refresh);
                        }
                    }
                });
                installationProgress.remove(instance.id());
                Platform.runLater(this::refresh);
            } catch (Exception e) {
                installationProgress.remove(instance.id());
                Platform.runLater(() -> {
                    refresh();
                    error("Falha na instalação", message(e));
                });
            }
        });
    }

    private void createDialog(Path importSource) {
        String dialogTitle = importSource == null ? "Criar nova instância" : "Importar instância";
        String actionText = importSource == null ? "Criar e instalar" : "Importar e preparar";

        TextField name = field(importSource == null ? "" : importSource.getFileName().toString(), "Minha instância");
        ComboBox<String> version = combo("Versão do Minecraft");

        ToggleButton releases = versionFilter("Lançamentos");
        ToggleButton snapshots = versionFilter("Snapshots");
        ToggleButton legacy = versionFilter("Antigas");
        ToggleGroup versionGroup = new ToggleGroup();
        releases.setToggleGroup(versionGroup);
        snapshots.setToggleGroup(versionGroup);
        legacy.setToggleGroup(versionGroup);
        releases.setSelected(true);
        HBox versionFilters = new HBox(4, releases, snapshots, legacy);
        versionFilters.getStyleClass().add("sleep-version-filter-bar");
        VBox versionPicker = new VBox(8, versionFilters, version);

        ComboBox<LoaderType> loader = new ComboBox<>();
        loader.getStyleClass().add("sleep-combo");
        loader.getItems().setAll(LoaderType.values());
        loader.setValue(LoaderType.VANILLA);
        loader.setMaxWidth(Double.MAX_VALUE);
        legacy.selectedProperty().addListener((obs, wasLegacy, isLegacy) -> {
            if (Boolean.TRUE.equals(isLegacy)) loader.setValue(LoaderType.VANILLA);
            loader.setDisable(Boolean.TRUE.equals(isLegacy));
        });

        ComboBox<String> loaderVersion = combo("Versão do loader");
        loaderVersion.setDisable(true);
        Label remoteState = label("Carregando versões oficiais…", "sleep-form-hint");

        Runnable reloadLoader = () -> {
            LoaderType type = loader.getValue();
            loaderVersion.getItems().clear();
            if (type == null || type == LoaderType.VANILLA) {
                loaderVersion.setDisable(true);
                loaderVersion.getEditor().clear();
                return;
            }
            loaderVersion.setDisable(false);
            loadLoaderVersions(type, currentComboValue(version), loaderVersion, remoteState, null);
        };

        loader.valueProperty().addListener((obs, oldValue, newValue) -> reloadLoader.run());
        version.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (loader.getValue() != LoaderType.VANILLA) reloadLoader.run();
        });
        version.getEditor().textProperty().addListener((obs, oldValue, newValue) -> {
            if (loader.getValue() != LoaderType.VANILLA && newValue != null && !newValue.isBlank()) {
                // Do not request on every keypress. The loader menu can be reselected to refresh manual values.
            }
        });

        VBox content = new VBox(12,
                formGroup("Nome", name),
                formGroup("Minecraft", versionPicker),
                formGroup("Loader", loader),
                formGroup("Versão do loader", loaderVersion),
                remoteState,
                label("A instalação começa automaticamente depois da criação.", "sleep-form-hint"));
        content.getStyleClass().add("sleep-dialog-content");

        loadMinecraftVersionsCategorized(version, remoteState, releases, snapshots, legacy);

        SleepDialogs.formAsync(root, dialogTitle, content, 560, 660, actionText, confirmed -> {
            if (!confirmed) return;
            try {
                String mc = currentComboValue(version);
                String lv = loader.getValue() == LoaderType.VANILLA ? null : currentComboValue(loaderVersion);
                MinecraftInstance created = importSource == null
                        ? services.instances().create(name.getText(), mc, loader.getValue(), lv)
                        : services.instances().importGameDirectory(importSource, name.getText(), mc, loader.getValue(), lv);
                services.settings().selectInstance(created.id());
                refresh();
                install(created, null);
            } catch (Exception e) {
                error(importSource == null ? "Não foi possível criar a instância" : "Não foi possível importar a instância", message(e));
            }
        });
    }

    private void importDialog() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Escolha a pasta do Minecraft/instância para importar");
        java.io.File selected = chooser.showDialog(root.getScene() == null ? null : root.getScene().getWindow());
        if (selected != null) createDialog(selected.toPath());
    }

    private void editDialog(MinecraftInstance instance) {
        String dialogTitle = "Editar " + instance.name();

        TextField name = field(instance.name(), "Nome da instância");
        ComboBox<String> minecraft = combo("Versão do Minecraft");
        minecraft.setValue(instance.minecraftVersion());

        ComboBox<LoaderType> loader = new ComboBox<>();
        loader.getStyleClass().add("sleep-combo");
        loader.getItems().setAll(LoaderType.values());
        loader.setValue(instance.loader());
        loader.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> loaderVersion = combo("Versão do loader");
        if (instance.loaderVersion() != null) loaderVersion.setValue(instance.loaderVersion());
        loaderVersion.setDisable(instance.loader() == LoaderType.VANILLA);

        TextField minimum = field(Integer.toString(instance.minimumMemoryMb()), "512");
        TextField maximum = field(Integer.toString(instance.maximumMemoryMb()), "4096");
        HBox memory = new HBox(10, formGroup("Mínima (MB)", minimum), formGroup("Máxima (MB)", maximum));
        HBox.setHgrow(minimum, Priority.ALWAYS);
        HBox.setHgrow(maximum, Priority.ALWAYS);

        TextField javaOverride = field(instance.javaExecutableOverride() == null ? "" : instance.javaExecutableOverride(), "Automático");

        TextArea jvm = area(String.join("\n", instance.jvmArguments()), "Um argumento JVM por linha", 5);
        TextArea game = area(String.join("\n", instance.gameArguments()), "Um argumento do jogo por linha", 5);
        TextArea notes = area(instance.notes() == null ? "" : instance.notes(), "Notas opcionais", 4);

        VBox general = new VBox(12,
                formGroup("Nome", name),
                formGroup("Minecraft", minecraft),
                formGroup("Loader", loader),
                formGroup("Versão do loader", loaderVersion),
                label("Memória", "sleep-form-label"), memory,
                formGroup("Java personalizado", javaOverride),
                label("Se você mudar Minecraft ou loader, o Sleep reinstala a definição ao salvar.", "sleep-form-hint"));
        general.getStyleClass().add("sleep-tab-content");

        VBox advanced = new VBox(12,
                formGroup("Argumentos JVM", jvm),
                formGroup("Argumentos do jogo", game),
                formGroup("Notas", notes));
        advanced.getStyleClass().add("sleep-tab-content");

        Tab generalTab = new Tab("Geral", general);
        generalTab.setClosable(false);
        Tab advancedTab = new Tab("Avançado", advanced);
        advancedTab.setClosable(false);
        TabPane tabs = new TabPane(generalTab, advancedTab);
        tabs.getStyleClass().add("sleep-tabs");
        tabs.setPrefHeight(500);

        loadMinecraftVersions(minecraft, null, instance.minecraftVersion());
        if (instance.loader() != LoaderType.VANILLA) {
            loadLoaderVersions(instance.loader(), instance.minecraftVersion(), loaderVersion, null, instance.loaderVersion());
        }

        Runnable reloadLoader = () -> {
            LoaderType type = loader.getValue();
            if (type == LoaderType.VANILLA) {
                loaderVersion.setDisable(true);
                loaderVersion.getEditor().clear();
            } else {
                loaderVersion.setDisable(false);
                loadLoaderVersions(type, currentComboValue(minecraft), loaderVersion, null, currentComboValue(loaderVersion));
            }
        };
        loader.valueProperty().addListener((obs, oldValue, newValue) -> reloadLoader.run());
        minecraft.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (loader.getValue() != LoaderType.VANILLA) reloadLoader.run();
        });

        SleepDialogs.formAsync(root, dialogTitle, tabs, 740, 680, "Salvar", confirmed -> {
            if (!confirmed) return;
            try {
                String newMc = currentComboValue(minecraft);
                String newLoaderVersion = loader.getValue() == LoaderType.VANILLA ? null : currentComboValue(loaderVersion);
                boolean definitionChanged = !instance.minecraftVersion().equals(newMc)
                        || instance.loader() != loader.getValue()
                        || !Objects.equals(instance.loaderVersion(), newLoaderVersion);

                MinecraftInstance updated = instance
                        .withDefinition(name.getText(), newMc, loader.getValue(), newLoaderVersion)
                        .withConfiguration(name.getText(), Integer.parseInt(minimum.getText().trim()), Integer.parseInt(maximum.getText().trim()),
                                lines(jvm.getText()), lines(game.getText()), javaOverride.getText(), notes.getText());
                services.instances().save(updated);
                refresh();
                if (definitionChanged) install(updated, null);
            } catch (Exception e) {
                error("Não foi possível salvar a instância", message(e));
            }
        });
    }

    private void duplicateDialog(MinecraftInstance instance) {
        TextField name = field(instance.name() + " - Cópia", "Nome da cópia");
        VBox content = new VBox(10,
                label("Será criada uma cópia isolada de mundos, mods e configurações.", "sleep-form-hint"),
                formGroup("Nome", name));
        content.getStyleClass().add("sleep-dialog-content");

        SleepDialogs.formAsync(root, "Duplicar instância", content, 480, 360, "Duplicar", confirmed -> {
            if (!confirmed) return;
            io.submit(() -> {
                try {
                    MinecraftInstance duplicate = services.instances().duplicate(instance.id(), name.getText());
                    Platform.runLater(() -> {
                        try { services.settings().selectInstance(duplicate.id()); } catch (IOException ignored) { }
                        refresh();
                    });
                } catch (Exception e) {
                    Platform.runLater(() -> error("Falha ao duplicar instância", message(e)));
                }
            });
        });
    }

    private void toggleFavorite(MinecraftInstance instance) {
        try {
            services.instances().save(instance.withFavorite(!instance.favorite()));
            refresh();
        } catch (IOException e) {
            error("Falha ao atualizar favorito", message(e));
        }
    }

    private void openFolder(MinecraftInstance instance) {
        try {
            Path path = services.instances().directoryFor(instance.id()).resolve("game");
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                throw new IOException("Abertura de pastas não está disponível.");
            }
            Desktop.getDesktop().open(path.toFile());
        } catch (Exception e) {
            error("Não foi possível abrir a pasta", message(e));
        }
    }

    private ToggleButton versionFilter(String text) {
        ToggleButton button = new ToggleButton(text);
        button.getStyleClass().add("sleep-version-filter-button");
        button.setFocusTraversable(false);
        return button;
    }

    private void loadMinecraftVersionsCategorized(
            ComboBox<String> version,
            Label state,
            ToggleButton releases,
            ToggleButton snapshots,
            ToggleButton legacy) {
        releases.setDisable(true);
        snapshots.setDisable(true);
        legacy.setDisable(true);
        io.submit(() -> {
            try {
                var manifest = new dev.sleep.minecraft.version.VersionManifestClient().fetch();
                Platform.runLater(() -> {
                    Runnable apply = () -> {
                        String category = releases.isSelected() ? "release" : snapshots.isSelected() ? "snapshot" : "legacy";
                        List<String> ids = manifest.versions().stream()
                                .filter(ref -> switch (category) {
                                    case "release" -> "release".equalsIgnoreCase(ref.type());
                                    case "snapshot" -> "snapshot".equalsIgnoreCase(ref.type());
                                    default -> ref.type() != null && ref.type().toLowerCase(java.util.Locale.ROOT).startsWith("old_");
                                })
                                .map(dev.sleep.minecraft.version.MinecraftVersionReference::id)
                                .toList();
                        version.getItems().setAll(ids);
                        if (ids.isEmpty()) {
                            version.getEditor().clear();
                            return;
                        }
                        if ("release".equals(category) && ids.contains(manifest.latestRelease())) version.setValue(manifest.latestRelease());
                        else if ("snapshot".equals(category) && ids.contains(manifest.latestSnapshot())) version.setValue(manifest.latestSnapshot());
                        else version.setValue(ids.getFirst());
                    };
                    releases.setOnAction(e -> apply.run());
                    snapshots.setOnAction(e -> apply.run());
                    legacy.setOnAction(e -> apply.run());
                    releases.setDisable(false);
                    snapshots.setDisable(false);
                    legacy.setDisable(false);
                    apply.run();
                    if (state != null) state.setText("Versões separadas por canal oficial.");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    releases.setDisable(false);
                    snapshots.setDisable(false);
                    legacy.setDisable(false);
                    if (state != null) state.setText("Sem acesso ao manifest. Digite a versão manualmente.");
                });
            }
        });
    }

    private void loadMinecraftVersions(ComboBox<String> version, Label state) {
        loadMinecraftVersions(version, state, null);
    }

    private void loadMinecraftVersions(ComboBox<String> version, Label state, String preferred) {
        io.submit(() -> {
            try {
                var manifest = new dev.sleep.minecraft.version.VersionManifestClient().fetch();
                Platform.runLater(() -> {
                    version.getItems().setAll(manifest.versions().stream().map(v -> v.id()).toList());
                    if (preferred != null && !preferred.isBlank()) version.setValue(preferred);
                    else version.setValue(manifest.latestRelease());
                    if (state != null) state.setText("Versões carregadas do manifest oficial.");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (preferred != null) version.setValue(preferred);
                    if (state != null) state.setText("Sem acesso ao manifest. Digite a versão manualmente.");
                });
            }
        });
    }

    private void loadLoaderVersions(LoaderType type, String mc, ComboBox<String> target, Label state, String preferred) {
        if (mc == null || mc.isBlank()) {
            if (state != null) state.setText("Escolha primeiro a versão do Minecraft.");
            return;
        }
        if (state != null) state.setText("Carregando versões de " + type.displayName() + "…");
        io.submit(() -> {
            try {
                var versions = services.loaders().versions(type, mc);
                Platform.runLater(() -> {
                    target.getItems().setAll(versions.stream().map(v -> v.version()).toList());
                    if (preferred != null && !preferred.isBlank()) target.setValue(preferred);
                    else if (!versions.isEmpty()) target.setValue(versions.getFirst().version());
                    if (state != null) state.setText(versions.isEmpty() ? "Nenhuma versão compatível encontrada." : "Loader carregado.");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (preferred != null && !preferred.isBlank()) target.setValue(preferred);
                    if (state != null) state.setText("Não foi possível carregar o loader; digite a versão manualmente.");
                });
            }
        });
    }

    private void delete(MinecraftInstance instance) {
        SleepDialogs.confirmAsync(
                root,
                "Excluir instância?",
                "A instância “" + instance.name() + "” será movida para a lixeira interna do Sleep.",
                "Excluir",
                confirmed -> {
                    if (!confirmed) return;
                    try {
                        services.instances().delete(instance.id());
                        if (instance.id().equals(services.settings().current().selectedInstanceId())) {
                            services.settings().selectInstance(null);
                        }
                        refresh();
                    } catch (Exception e) {
                        error("Não foi possível excluir", message(e));
                    }
                }
        );
    }

    private VBox formGroup(String title, Node control) {
        Label label = label(title, "sleep-form-label");
        VBox box = new VBox(6, label, control);
        VBox.setVgrow(control, Priority.NEVER);
        return box;
    }

    private TextField field(String value, String prompt) {
        TextField field = new TextField(value == null ? "" : value);
        field.setPromptText(prompt);
        field.getStyleClass().add("sleep-field");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private ComboBox<String> combo(String prompt) {
        ComboBox<String> combo = new ComboBox<>();
        combo.setEditable(true);
        combo.setPromptText(prompt);
        combo.getStyleClass().add("sleep-combo");
        combo.setMaxWidth(Double.MAX_VALUE);
        return combo;
    }

    private TextArea area(String value, String prompt, int rows) {
        TextArea area = new TextArea(value == null ? "" : value);
        area.setPromptText(prompt);
        area.setPrefRowCount(rows);
        area.setWrapText(false);
        area.getStyleClass().add("sleep-text-area");
        return area;
    }

    private List<String> lines(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split("\\R")).map(String::trim).filter(s -> !s.isBlank()).toList();
    }

    private String currentComboValue(ComboBox<String> combo) {
        String text = combo.isEditable() ? combo.getEditor().getText() : null;
        if (text != null && !text.isBlank()) return text.trim();
        String value = combo.getValue();
        return value == null ? "" : value.trim();
    }

    private String formatPlaytime(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        return hours > 0 ? hours + "h " + minutes + "min" : minutes + "min";
    }

    private void error(String header, String message) {
        SleepDialogs.error(root, header, message);
    }

    private String message(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }

    private Label label(String text, String css) {
        Label label = new Label(text);
        label.getStyleClass().add(css);
        label.setWrapText(true);
        return label;
    }

    private Button button(String text, boolean primary) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-button", primary ? "sleep-button-primary" : "sleep-button-ghost");
        return button;
    }

    @Override
    public void close() {
        io.shutdownNow();
    }

    private record InstallProgress(String stage, Long percent) { }
}
