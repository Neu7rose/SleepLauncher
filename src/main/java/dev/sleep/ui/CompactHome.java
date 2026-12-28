package dev.sleep.ui;

import dev.sleep.BuildInfo;
import dev.sleep.SleepServices;
import dev.sleep.auth.Account;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.minecraft.install.MinecraftInstallListener;
import dev.sleep.process.RuntimeState;
import dev.sleep.ui.dialog.SleepDialogs;
import dev.sleep.update.UpdateDialog;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.util.function.BiConsumer;

/** Single compact entry point. The existing management views load only on first use. */
public final class CompactHome implements AutoCloseable {
    private final Stage stage;
    private final SleepServices services;
    private final BorderPane root = new BorderPane();
    private final MenuButton profiles = new MenuButton();
    private final Button version = new Button();
    private final Button play = new Button();
    private final Button account = new Button();
    private final Label detail = new Label();
    private final ProgressBar progress = new ProgressBar();
    private final BiConsumer<String, RuntimeState> listener;
    private MinecraftInstance selected;
    private Account current;
    private AppShell manager;
    private Stage tools;
    private double dx, dy;

    public CompactHome(Stage stage, SleepServices services) {
        this.stage = stage;
        this.services = services;
        root.getStyleClass().add("compact");
        root.setTop(titleBar());
        root.setCenter(body());
        root.setBottom(footer());
        listener = (id, state) -> Platform.runLater(() -> {
            if (selected != null && selected.id().equals(id)) renderState(state);
        });
        services.runtimeStates().addListener(listener);
        reload();
    }

    public BorderPane root() { return root; }

    private HBox titleBar() {
        Label title = new Label("Sleep Launcher");
        title.getStyleClass().add("caption");
        title.setMaxWidth(Double.MAX_VALUE);
        title.setMaxHeight(Double.MAX_VALUE);
        title.setAlignment(Pos.CENTER);
        HBox.setHgrow(title, Priority.ALWAYS);
        title.setOnMousePressed(e -> {
            dx = e.getScreenX() - stage.getX();
            dy = e.getScreenY() - stage.getY();
        });
        title.setOnMouseDragged(e -> {
            if (!stage.isMaximized() && e.isPrimaryButtonDown()) {
                stage.setX(e.getScreenX() - dx);
                stage.setY(e.getScreenY() - dy);
            }
        });
        title.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) maximize();
        });
        Region balance = new Region();
        balance.setPrefWidth(55);
        HBox bar = new HBox(8,
                dot("×", "Fechar", "#ff605c", stage::close),
                dot("−", "Minimizar", "#ffbd44", () -> stage.setIconified(true)),
                dot("+", "Maximizar ou restaurar", "#28c941", this::maximize),
                title, balance);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPrefHeight(40);
        bar.setPadding(new Insets(0, 18, 0, 18));
        return bar;
    }

    private void maximize() { stage.setMaximized(!stage.isMaximized()); }

    private Button dot(String glyph, String name, String color, Runnable action) {
        Button button = new Button(glyph);
        button.setAccessibleText(name);
        button.setStyle("-fx-background-color: " + color + ";");
        button.getStyleClass().add("dot");
        button.setOnAction(e -> action.run());
        ScaleTransition motion = new ScaleTransition(Duration.millis(110), button);
        button.hoverProperty().addListener((obs, old, hover) -> {
            motion.stop();
            motion.setToX(hover ? 1.16 : 1);
            motion.setToY(hover ? 1.16 : 1);
            motion.play();
        });
        return button;
    }

    private SVGPath icon(String data) {
        SVGPath shape = new SVGPath();
        shape.setContent(data);
        shape.getStyleClass().add("symbol");
        return shape;
    }

    private VBox body() {
        SVGPath moon = icon("M28 0 A29 29 0 1 0 56 37 A25 25 0 0 1 28 0 "
                + "M41 3 Q42 15 55 16 Q42 17 41 30 Q40 17 27 16 Q40 15 41 3");
        moon.getStyleClass().add("moon");
        Label brand = new Label("Sleep Launcher");
        brand.getStyleClass().add("brand");
        Label edition = new Label("Minecraft  ·  Java Edition");
        edition.getStyleClass().add("edition");
        VBox wordmark = new VBox(0, brand, edition);
        wordmark.setAlignment(Pos.CENTER_LEFT);
        HBox hero = new HBox(15, moon, wordmark);
        hero.setAlignment(Pos.CENTER);
        hero.setPrefHeight(105);

        profiles.getStyleClass().add("picker");
        profiles.setPrefWidth(228);
        profiles.setAccessibleText("Instância");
        version.getStyleClass().add("picker");
        version.setPrefWidth(204);
        version.setTooltip(new Tooltip("Gerenciar versões e instâncias"));
        version.setOnAction(e -> open(NavigationRoute.INSTANCES, false));
        HBox selectors = new HBox(10, profiles, version);
        selectors.setAlignment(Pos.CENTER);

        play.getStyleClass().add("play");
        play.setMaxWidth(Double.MAX_VALUE);
        play.setOnAction(e -> launch());
        play.setDefaultButton(true);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setVisible(false);
        detail.getStyleClass().add("caption");
        detail.setMaxWidth(440);
        VBox status = new VBox(2, progress, detail);
        status.setAlignment(Pos.TOP_CENTER);
        status.setPrefHeight(24);
        VBox main = new VBox(10, hero, selectors, play, status);
        main.setAlignment(Pos.CENTER);
        main.setMaxWidth(442);
        return main;
    }

    private HBox footer() {
        account.setGraphic(icon("M8 0a4 4 0 1 0 0 8a4 4 0 1 0 0 -8 M0 17Q0 10 8 10Q16 10 16 17Z"));
        account.setMaxWidth(199);
        account.setOnAction(e -> open(NavigationRoute.SETTINGS, true));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button build = new Button("v" + BuildInfo.VERSION);
        build.getStyleClass().add("build");
        build.setTooltip(new Tooltip("Verificar atualizações"));
        build.setOnAction(e -> UpdateDialog.show(stage, services));
        Button library = new Button("Biblioteca");
        library.setOnAction(e -> open(NavigationRoute.LIBRARY, false));
        Button settings = new Button("", icon("M0 3H3V1H6V3H17V5H6V7H3V5H0Z "
                + "M0 11H11V9H14V11H17V13H14V15H11V13H0Z"));
        settings.setAccessibleText("Configurações");
        settings.setTooltip(new Tooltip("Configurações"));
        settings.setOnAction(e -> open(NavigationRoute.SETTINGS, false));
        HBox bottom = new HBox(6, account, gap, build, library, settings);
        bottom.getStyleClass().add("footer");
        bottom.setAlignment(Pos.CENTER_LEFT);
        return bottom;
    }

    private void open(NavigationRoute route, boolean accounts) {
        if (manager == null) {
            manager = new AppShell(BuildInfo.VERSION, services);
            tools = new Stage();
            tools.initOwner(stage);
            tools.initModality(Modality.WINDOW_MODAL);
            tools.setTitle("Sleep Launcher · Gerenciar");
            var bounds = Screen.getScreensForRectangle(stage.getX(), stage.getY(),
                    stage.getWidth(), stage.getHeight()).stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
            Scene scene = new Scene(new StackPane(manager.root()), Math.min(1160, bounds.getWidth() - 40),
                    Math.min(740, bounds.getHeight() - 70));
            scene.getStylesheets().add(getClass().getResource("/styles/sleep-theme.css").toExternalForm());
            tools.setScene(scene);
            tools.setOnHidden(e -> reload());
        }
        if (accounts) manager.openAccounts();
        else manager.navigate(route);
        tools.show();
    }

    private void reload() {
        try {
            var settings = services.settings().current();
            current = services.authentication().accounts().stream()
                    .filter(a -> !a.offline() && a.id().equals(settings.selectedAccountId())).findFirst().orElse(null);
            account.setText(current == null ? "Entrar com Microsoft" : current.username());
            var all = services.instances().findAll();
            selected = all.stream().filter(i -> i.id().equals(settings.selectedInstanceId()))
                    .findFirst().orElse(all.isEmpty() ? null : all.getFirst());
            profiles.getItems().clear();
            for (MinecraftInstance item : all) {
                MenuItem entry = new MenuItem(item.name());
                entry.setOnAction(e -> {
                    try {
                        services.settings().selectInstance(item.id());
                        reload();
                    } catch (IOException failed) {
                        detail.setText("Não foi possível salvar a seleção.");
                    }
                });
                profiles.getItems().add(entry);
            }
            MenuItem manage = new MenuItem("Gerenciar instâncias…");
            manage.setOnAction(e -> open(NavigationRoute.INSTANCES, false));
            profiles.getItems().add(manage);
            profiles.setText(selected == null ? "Selecionar instância" : selected.name());
            version.setText(selected == null ? "Escolher versão" :
                    selected.minecraftVersion() + "  ·  " + selected.loader().displayName());
            renderState(selected == null ? RuntimeState.STOPPED : services.runtimeStates().state(selected.id()));
        } catch (IOException error) {
            play.setDisable(true);
            play.setText("INDISPONÍVEL");
            detail.setText("Confira as contas e instâncias nas configurações.");
        }
    }

    private void renderState(RuntimeState state) {
        String action = switch (state) {
            case VERIFYING -> "VERIFICANDO ARQUIVOS";
            case DOWNLOADING -> "BAIXANDO";
            case INSTALLING -> "INSTALANDO";
            case PREPARING -> "PREPARANDO";
            case LAUNCHING -> "INICIANDO MINECRAFT";
            case RUNNING -> "MINECRAFT EM EXECUÇÃO";
            default -> selected == null ? "CRIAR INSTÂNCIA" : "JOGAR";
        };
        boolean idle = state == RuntimeState.READY || state == RuntimeState.STOPPED || state == RuntimeState.ERROR;
        play.setText(action);
        play.setDisable(!idle);
        play.setGraphic(idle ? icon("M0 0 L11 7 L0 14Z") : null);
        progress.setVisible(!idle && state != RuntimeState.RUNNING);
        progress.setProgress(progress.isVisible() ? -1 : 0);
        detail.setText(state == RuntimeState.ERROR ? "Falha ao iniciar. Confira a instalação e a conta." : "");
    }

    private void launch() {
        if (selected == null) { open(NavigationRoute.INSTANCES, false); return; }
        if (current == null) { open(NavigationRoute.SETTINGS, true); return; }
        String id = selected.id();
        renderState(RuntimeState.VERIFYING);
        services.launch().launch(selected, current, new MinecraftInstallListener() {
            private long last;
            @Override public synchronized void onFileProgress(String name, long downloaded, Long total) {
                if (total == null || total <= 0 || System.nanoTime() - last < 100_000_000L) return;
                last = System.nanoTime();
                double fraction = Math.clamp((double) downloaded / total, 0, 1);
                Platform.runLater(() -> {
                    if (selected != null && selected.id().equals(id) && progress.isVisible()) {
                        progress.setProgress(fraction);
                        detail.setText("Arquivo atual  ·  " + Math.round(fraction * 100) + "%");
                    }
                });
            }
        }, null).whenComplete((game, error) -> Platform.runLater(() -> {
            if (selected != null && selected.id().equals(id)) renderState(services.runtimeStates().state(id));
            if (error != null) SleepDialogs.info(root, "Falha ao iniciar Minecraft",
                    "Verifique a conexão, a conta selecionada e os arquivos da instância.");
        }));
    }

    @Override public void close() {
        services.runtimeStates().removeListener(listener);
        if (manager != null) manager.close();
    }
}
