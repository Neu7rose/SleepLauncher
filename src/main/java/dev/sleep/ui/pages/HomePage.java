package dev.sleep.ui.pages;

import dev.sleep.BuildInfo;
import dev.sleep.SleepServices;
import dev.sleep.auth.Account;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.minecraft.install.MinecraftInstallListener;
import dev.sleep.process.RuntimeState;
import dev.sleep.ui.dialog.SleepDialogs;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

public final class HomePage implements AutoCloseable {
    private final VBox root = new VBox(18);
    private final SleepServices services;
    private final Runnable openInstances;
    private final Runnable openSettings;
    private final AtomicReference<String> selectedId = new AtomicReference<>();
    private final BiConsumer<String, RuntimeState> stateListener;

    public HomePage(SleepServices services, Runnable openInstances, Runnable openSettings) {
        this.services = services;
        this.openInstances = openInstances;
        this.openSettings = openSettings;
        root.getStyleClass().add("sleep-page");
        stateListener = (id, state) -> {
            if (id.equals(selectedId.get())) Platform.runLater(this::refresh);
        };
        services.runtimeStates().addListener(stateListener);
        refresh();
    }

    public Node root() {
        return root;
    }

    public void refresh() {
        root.getChildren().clear();
        root.getChildren().add(label("INÍCIO", "sleep-eyebrow"));

        try {
            List<MinecraftInstance> all = services.instances().findAll();
            if (all.isEmpty()) {
                selectedId.set(null);
                Button create = primary("Nova instância");
                create.setOnAction(e -> openInstances.run());

                VBox empty = new VBox(10,
                        label("PRIMEIROS PASSOS", "sleep-eyebrow"),
                        title("Nenhuma instância ainda"),
                        secondary("Crie uma instalação do Minecraft ou importe uma existente."),
                        create);
                empty.getStyleClass().addAll("sleep-home-empty", "sleep-home-hero");

                root.getChildren().add(empty);
                addChangelogSection();
                return;
            }

            MinecraftInstance active = selectInstance(all);
            selectedId.set(active.id());
            RuntimeState state = services.runtimeStates().state(active.id());

            String loader = active.loader().displayName()
                    + (active.loaderVersion() == null ? "" : " " + active.loaderVersion());

            VBox identity = new VBox(5,
                    label("INSTÂNCIA ATIVA", "sleep-eyebrow"),
                    title(active.name()),
                    secondary("Minecraft " + active.minecraftVersion() + " · " + loader));
            HBox.setHgrow(identity, Priority.ALWAYS);

            Label statePill = label(statusText(active, state), "sleep-status-pill");
            statePill.getStyleClass().add(stateClass(active, state));

            HBox top = new HBox(14, identity, statePill);
            top.setAlignment(Pos.CENTER_LEFT);

            Button play = primary(playText(state));
            play.getStyleClass().add("sleep-play-button");
            play.setDisable(state != RuntimeState.STOPPED && state != RuntimeState.READY && state != RuntimeState.ERROR);
            play.setOnAction(e -> play(active));

            Button manage = ghost("Gerenciar");
            manage.setOnAction(e -> openInstances.run());

            Button account = ghost(accountText());
            account.setOnAction(e -> openSettings.run());

            HBox actions = new HBox(9, play, manage, account);
            actions.setAlignment(Pos.CENTER_LEFT);

            HBox metrics = new HBox(10,
                    metric("Instalação", installationText(active.installationState())),
                    metric("Tempo jogado", formatPlaytime(active.playTimeSeconds())),
                    metric("Conta", accountText()));

            VBox hero = new VBox(20, top, actions, metrics);
            hero.getStyleClass().add("sleep-home-hero");
            root.getChildren().add(hero);

            addChangelogSection();
        } catch (Exception e) {
            root.getChildren().addAll(title("Não foi possível carregar o launcher"), secondary(message(e)));
        }
    }

    private void addChangelogSection() {
        Region gap = new Region();
        gap.setMinHeight(10);
        root.getChildren().add(gap);
        root.getChildren().add(label("CHANGELOG", "sleep-section-heading"));
        root.getChildren().add(changelogPanel());
    }

    private Node changelogPanel() {
        HBox track = new HBox(12,
                changelogEntry("v" + BuildInfo.VERSION, "Versões e compatibilidade",
                        "Lançamentos, snapshots e antigas separados", "Suporte aprimorado a versões pre-1.6", "Diálogos e painéis visuais corrigidos"),
                changelogEntry("v0.1.9", "Discord e contas",
                        "Rich Presence minimalista", "Perfil offline disponível", "Reconexão silenciosa com Discord"),
                changelogEntry("v0.1.8", "Home",
                        "Changelog horizontal", "Cards por versão", "Navegação sem crescer a página"),
                changelogEntry("v0.1.7", "Interface",
                        "Biblioteca reorganizada", "Configurações estabilizadas", "Modais de erro refeitos"));
        track.getStyleClass().add("sleep-changelog-track");
        track.setFillHeight(true);

        ScrollPane scroll = new ScrollPane(track);
        scroll.getStyleClass().add("sleep-changelog-scroll");
        scroll.setFitToHeight(true);
        scroll.setFitToWidth(false);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setFocusTraversable(false);
        scroll.setMinHeight(176);
        scroll.setPrefHeight(176);
        scroll.setMaxHeight(176);
        return scroll;
    }

    private Node changelogEntry(String version, String heading, String... changes) {
        Label versionLabel = label(version, "sleep-changelog-version");
        Label title = label(heading, "sleep-changelog-item-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, title, spacer, versionLabel);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox changeList = new VBox(4);
        for (String change : changes) {
            Label item = label("• " + change, "sleep-changelog-item-text");
            changeList.getChildren().add(item);
        }

        VBox card = new VBox(9, header, changeList);
        card.getStyleClass().add("sleep-changelog-entry");
        card.setMinWidth(304);
        card.setPrefWidth(304);
        card.setMaxWidth(304);
        card.setMinHeight(136);
        card.setPrefHeight(136);
        card.setMaxHeight(136);
        return card;
    }

    private MinecraftInstance selectInstance(List<MinecraftInstance> all) throws IOException {
        String selected = services.settings().current().selectedInstanceId();
        MinecraftInstance chosen = selected == null ? null : all.stream().filter(i -> i.id().equals(selected)).findFirst().orElse(null);
        if (chosen == null) {
            chosen = all.getFirst();
            services.settings().selectInstance(chosen.id());
        }
        return chosen;
    }

    private void play(MinecraftInstance instance) {
        try {
            Account account = selectedAccount();
            if (account == null) {
                SleepDialogs.info(root, "Conta necessária", "Adicione e selecione uma conta em Configurações → Contas.");
                openSettings.run();
                return;
            }

            services.runtimeStates().set(instance.id(), RuntimeState.VERIFYING);
            refresh();
            services.launch().launch(instance, account, new MinecraftInstallListener() {
                @Override
                public void onStage(String stage) {
                    Platform.runLater(() -> {
                        root.setUserData(stage);
                        refresh();
                    });
                }

                @Override
                public void onFileProgress(String name, long downloaded, Long total) {
                    if (total != null && total > 0) {
                        long percent = Math.min(100, Math.max(0, downloaded * 100 / total));
                        Platform.runLater(() -> {
                            root.setUserData(name + " · " + percent + "%");
                            refresh();
                        });
                    }
                }
            }, (stream, line) -> { }).whenComplete((process, error) -> Platform.runLater(() -> {
                if (error != null) {
                    SleepDialogs.error(root, "Não foi possível iniciar Minecraft", "O Sleep não conseguiu concluir a inicialização.", message(error));
                }
                refresh();
            }));
        } catch (Exception e) {
            SleepDialogs.error(root, "Não foi possível iniciar Minecraft", "O Sleep não conseguiu concluir a inicialização.", message(e));
        }
    }

    private Account selectedAccount() throws IOException {
        List<Account> list = services.authentication().accounts();
        String id = services.settings().current().selectedAccountId();
        return id == null ? null : list.stream().filter(a -> a.id().equals(id)).findFirst().orElse(null);
    }

    private String accountText() {
        try {
            Account account = selectedAccount();
            return account == null ? "Adicionar conta" : account.username();
        } catch (Exception e) {
            return "Contas";
        }
    }

    private String statusText(MinecraftInstance instance, RuntimeState state) {
        Object stage = root.getUserData();
        if (state == RuntimeState.DOWNLOADING || state == RuntimeState.INSTALLING || state == RuntimeState.PREPARING) {
            return stage instanceof String value ? value : state.name();
        }
        return switch (state) {
            case RUNNING -> "Minecraft em execução";
            case LAUNCHING -> "Iniciando Minecraft";
            case VERIFYING -> "Verificando";
            case ERROR -> "Erro na última operação";
            default -> installationText(instance.installationState());
        };
    }

    private String stateClass(MinecraftInstance instance, RuntimeState state) {
        if (state == RuntimeState.ERROR || instance.installationState() == InstanceInstallationState.ERROR) return "sleep-status-error";
        if (state == RuntimeState.RUNNING || instance.installationState() == InstanceInstallationState.READY) return "sleep-status-ready";
        if (state != RuntimeState.STOPPED && state != RuntimeState.READY) return "sleep-status-working";
        return "sleep-status-idle";
    }

    private String installationText(InstanceInstallationState state) {
        return switch (state) {
            case NOT_INSTALLED -> "Não instalada";
            case VERIFYING -> "Verificando";
            case DOWNLOADING -> "Baixando";
            case INSTALLING -> "Instalando";
            case READY -> "Pronta";
            case ERROR -> "Erro";
        };
    }

    private String playText(RuntimeState state) {
        return switch (state) {
            case VERIFYING -> "VERIFICANDO";
            case DOWNLOADING -> "BAIXANDO";
            case INSTALLING -> "INSTALANDO";
            case PREPARING -> "PREPARANDO";
            case LAUNCHING -> "INICIANDO";
            case RUNNING -> "JOGANDO";
            case ERROR, READY, STOPPED -> "JOGAR";
        };
    }

    private Node metric(String name, String value) {
        Label nameLabel = label(name, "sleep-form-hint");
        Label valueLabel = label(value == null || value.isBlank() ? "—" : value, "sleep-instance-name");
        VBox box = new VBox(4, nameLabel, valueLabel);
        box.getStyleClass().add("sleep-home-metric");
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private String formatPlaytime(long seconds) {
        if (seconds <= 0) return "Ainda não jogado";
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        return hours > 0 ? hours + "h " + minutes + "min" : minutes + "min";
    }

    private Label title(String text) { return label(text, "sleep-title"); }
    private Label secondary(String text) { return label(text, "sleep-secondary"); }

    private Label label(String text, String css) {
        Label label = new Label(text);
        label.getStyleClass().add(css);
        label.setWrapText(true);
        return label;
    }

    private Button primary(String text) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-button", "sleep-button-primary");
        return button;
    }

    private Button ghost(String text) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-button", "sleep-button-ghost");
        return button;
    }

    private String message(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current != current.getCause()) {
            current = current.getCause();
        }
        String text = current.getMessage();
        if (text == null || text.isBlank()) {
            text = current.getClass().getSimpleName();
        }
        return text;
    }

    @Override
    public void close() {
        services.runtimeStates().removeListener(stateListener);
    }
}
