package dev.sleep.ui.pages;

import dev.sleep.SleepServices;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.mods.modrinth.ModrinthContentType;
import dev.sleep.ui.dialog.ModrinthBrowserDialog;
import dev.sleep.ui.dialog.SleepDialogs;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LibraryPage {
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    private final VBox root = new VBox(18);
    private final SleepServices services;
    private final VBox versionList = new VBox(7);
    private final VBox detail = new VBox(16);
    private final List<Button> versionButtons = new ArrayList<>();
    private ScrollPane versionScroll;
    private MinecraftInstance current;

    public LibraryPage(SleepServices services) {
        this.services = services;
        root.getStyleClass().add("sleep-page");
        refresh();
    }

    public Node root() { return root; }

    public void refresh() {
        root.getChildren().clear();
        versionList.getChildren().clear();
        versionButtons.clear();
        detail.getChildren().clear();

        root.getChildren().addAll(
                label("BIBLIOTECA", "sleep-eyebrow"),
                label("Sua biblioteca", "sleep-title"),
                label("Escolha uma instância e gerencie o conteúdo instalado nela.", "sleep-secondary"));

        try {
            List<MinecraftInstance> instances = new ArrayList<>(services.instances().findAll());
            instances.sort(Comparator.comparing(MinecraftInstance::favorite).reversed()
                    .thenComparing(MinecraftInstance::name, String.CASE_INSENSITIVE_ORDER));

            if (instances.isEmpty()) {
                VBox empty = new VBox(7,
                        label("Nenhuma versão disponível", "sleep-empty-title"),
                        label("Crie uma instância primeiro para acessar mods, mundos e outros conteúdos.", "sleep-secondary"));
                empty.getStyleClass().add("sleep-empty-state");
                root.getChildren().add(empty);
                return;
            }

            String selectedId = services.settings().current().selectedInstanceId();
            MinecraftInstance preferred = instances.stream()
                    .filter(i -> i.id().equals(selectedId))
                    .findFirst()
                    .orElse(instances.getFirst());

            for (MinecraftInstance instance : instances) addVersionButton(instance);

            versionScroll = new ScrollPane(versionList);
            versionScroll.setFitToWidth(true);
            versionScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            versionScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            versionScroll.getStyleClass().add("sleep-library-version-scroll");
            VBox.setVgrow(versionScroll, Priority.ALWAYS);

            Label railTitle = label("INSTÂNCIAS", "sleep-library-rail-title");
            Label railCount = label(instances.size() + (instances.size() == 1 ? " perfil" : " perfis"), "sleep-form-hint");
            VBox railHeading = new VBox(2, railTitle, railCount);
            VBox rail = new VBox(12, railHeading, versionScroll);
            rail.getStyleClass().add("sleep-library-rail");
            rail.setMinWidth(236);
            rail.setPrefWidth(236);
            rail.setMaxWidth(236);

            ScrollPane detailScroll = new ScrollPane(detail);
            detailScroll.setFitToWidth(true);
            detailScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            detailScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            detailScroll.getStyleClass().add("sleep-library-detail-scroll");
            HBox.setHgrow(detailScroll, Priority.ALWAYS);

            HBox body = new HBox(20, rail, detailScroll);
            body.setAlignment(Pos.TOP_LEFT);
            VBox.setVgrow(body, Priority.ALWAYS);
            root.getChildren().add(body);

            select(preferred);
            Platform.runLater(() -> {
                if (versionScroll != null) versionScroll.setVvalue(0);
            });
        } catch (Exception e) {
            root.getChildren().add(label("Não foi possível ler a biblioteca: " + message(e), "sleep-error-text"));
        }
    }

    private void addVersionButton(MinecraftInstance instance) {
        Label name = label(instance.name(), "sleep-library-version-name");
        Label metadata = label("Minecraft " + instance.minecraftVersion() + " · " + instance.loader().displayName(), "sleep-form-hint");
        VBox text = new VBox(2, name, metadata);
        HBox.setHgrow(text, Priority.ALWAYS);

        Label state = label(statusLabel(instance), "sleep-library-version-state");
        HBox content = new HBox(10, text, state);
        content.setAlignment(Pos.CENTER_LEFT);

        Button button = new Button();
        button.setGraphic(content);
        button.setFocusTraversable(false);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinHeight(58);
        button.setPrefHeight(58);
        button.setMaxHeight(58);
        button.getStyleClass().add("sleep-library-version-item");
        button.setOnAction(e -> {
            select(instance);
        });
        button.setUserData(instance.id());
        versionButtons.add(button);
        versionList.getChildren().add(button);
    }

    private String statusLabel(MinecraftInstance instance) {
        return switch (instance.installationState()) {
            case READY -> "Pronta";
            case ERROR -> "Erro";
            case DOWNLOADING -> "Baixando";
            case INSTALLING -> "Instalando";
            case VERIFYING -> "Verificando";
            case NOT_INSTALLED -> "Pendente";
        };
    }

    private void select(MinecraftInstance instance) {
        current = instance;
        versionButtons.forEach(button -> button.pseudoClassStateChanged(
                SELECTED, instance.id().equals(button.getUserData())));
        try { services.settings().selectInstance(instance.id()); } catch (Exception ignored) { }
        Thread.ofVirtual().name("sleep-library-prewarm").start(() -> services.loaders().warmup(instance));
        renderDetail();
    }

    private void renderDetail() {
        detail.getChildren().clear();
        if (current == null) return;

        final Path game;
        try {
            game = services.instances().directoryFor(current.id()).resolve("game");
        } catch (IOException e) {
            VBox error = new VBox(7,
                    label("Não foi possível abrir esta biblioteca", "sleep-empty-title"),
                    label(message(e), "sleep-secondary"));
            error.getStyleClass().add("sleep-empty-state");
            detail.getChildren().add(error);
            return;
        }

        Label name = label(current.name(), "sleep-settings-title");
        Label version = label("Minecraft " + current.minecraftVersion() + " · " + current.loader().displayName()
                + (current.loaderVersion() == null ? "" : " " + current.loaderVersion()), "sleep-secondary");
        VBox headerText = new VBox(3, name, version);
        HBox.setHgrow(headerText, Priority.ALWAYS);
        Button openGame = button("Abrir pasta", false);
        openGame.setOnAction(e -> open(game));
        HBox header = new HBox(12, headerText, openGame);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("sleep-library-detail-header");

        detail.getChildren().add(header);
        detail.getChildren().add(modsSection(game.resolve("mods")));
        detail.getChildren().add(categoryRow("Resource packs", "Pacotes de recursos", game.resolve("resourcepacks"), List.of(".zip"), ModrinthContentType.RESOURCE_PACK));
        detail.getChildren().add(categoryRow("Shaders", "Shader packs desta versão", game.resolve("shaderpacks"), List.of(".zip"), ModrinthContentType.SHADER));
        detail.getChildren().add(categoryRow("Mundos", "Saves locais", game.resolve("saves"), List.of(), null));
        detail.getChildren().add(categoryRow("Screenshots", "Capturas do Minecraft", game.resolve("screenshots"), List.of(".png", ".jpg", ".jpeg"), null));
    }

    private Node modsSection(Path directory) {
        try { Files.createDirectories(directory); } catch (Exception ignored) { }
        VBox installed = new VBox(6);
        try (var stream = Files.list(directory)) {
            List<Path> files = stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".jar"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                    .toList();
            if (files.isEmpty()) {
                installed.getChildren().add(label("Nenhum mod instalado nesta instância.", "sleep-secondary"));
            } else {
                for (Path file : files) {
                    Label fileName = label(file.getFileName().toString(), "sleep-library-file-name");
                    Label size = label(formatSize(safeSize(file)), "sleep-form-hint");
                    HBox row = new HBox(10, fileName, spacer(), size);
                    row.setAlignment(Pos.CENTER_LEFT);
                    row.getStyleClass().add("sleep-library-file-row");
                    installed.getChildren().add(row);
                }
            }
        } catch (Exception e) {
            installed.getChildren().add(label("Não foi possível listar os mods: " + message(e), "sleep-error-text"));
        }

        Label title = label("Mods", "sleep-section-title");
        Label description = label("Instalados apenas para esta versão.", "sleep-secondary");
        VBox text = new VBox(3, title, description);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button browse = button("Explorar Modrinth", true);
        browse.setDisable(current.loader() == LoaderType.VANILLA);
        browse.setOnAction(e -> ModrinthBrowserDialog.show(root, services, current, ModrinthContentType.MOD, this::renderDetail));
        Button open = button("Abrir pasta", false);
        open.setOnAction(e -> open(directory));
        HBox actions = new HBox(8, open, browse);
        HBox top = new HBox(12, text, actions);
        top.setAlignment(Pos.CENTER_LEFT);

        VBox block = new VBox(13, top, installed);
        block.getStyleClass().add("sleep-library-detail-block");
        if (current.loader() == LoaderType.VANILLA) {
            block.getChildren().add(1, label("Para instalar mods pelo Sleep, use uma instância Fabric, Quilt, Forge ou NeoForge.", "sleep-form-hint"));
        }
        return block;
    }

    private Node categoryRow(String title, String description, Path directory, List<String> extensions, ModrinthContentType browseType) {
        long count = 0;
        try {
            Files.createDirectories(directory);
            try (var stream = Files.list(directory)) {
                count = stream.filter(path -> extensions.isEmpty() || extensions.stream()
                        .anyMatch(ext -> path.getFileName().toString().toLowerCase().endsWith(ext))).count();
            }
        } catch (Exception ignored) { }
        Label titleLabel = label(title, "sleep-instance-name");
        Label detailLabel = label(description + " · " + count + (count == 1 ? " item" : " itens"), "sleep-secondary");
        VBox info = new VBox(3, titleLabel, detailLabel);
        HBox.setHgrow(info, Priority.ALWAYS);
        Button open = button("Abrir pasta", false);
        open.setOnAction(e -> open(directory));
        HBox actions = new HBox(8);
        actions.getChildren().add(open);
        if (browseType != null) {
            Button browse = button("Explorar Modrinth", true);
            browse.setOnAction(e -> ModrinthBrowserDialog.show(root, services, current, browseType, this::renderDetail));
            actions.getChildren().add(browse);
        }
        HBox row = new HBox(10, info, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("sleep-library-row");
        return row;
    }

    private void open(Path directory) {
        try {
            Files.createDirectories(directory);
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                throw new IllegalStateException("Abertura de pastas não está disponível.");
            }
            Desktop.getDesktop().open(directory.toFile());
        } catch (Exception e) {
            SleepDialogs.error(root, "Não foi possível abrir a pasta", message(e));
        }
    }

    private Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    private long safeSize(Path file) {
        try { return Files.size(file); } catch (Exception ignored) { return 0; }
    }

    private String formatSize(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) return String.format(java.util.Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024 * 1024));
        if (bytes >= 1024L * 1024) return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024));
        if (bytes >= 1024) return String.format(java.util.Locale.ROOT, "%.1f KB", bytes / 1024.0);
        return bytes + " B";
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
}
