package dev.sleep.ui.pages;

import dev.sleep.SleepApplication;
import dev.sleep.SleepServices;
import dev.sleep.auth.Account;
import dev.sleep.auth.MinecraftAppRegistrationException;
import dev.sleep.auth.MinecraftServicesLoginException;
import dev.sleep.java.JavaInstallation;
import dev.sleep.settings.LauncherSettings;
import dev.sleep.ui.dialog.SleepDialogs;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.awt.Desktop;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SettingsPage implements AutoCloseable {
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    private final VBox root = new VBox(20);
    private final StackPane contentHost = new StackPane();
    private final VBox accountsBox = new VBox(8);
    private final VBox javaBox = new VBox(8);
    private final SleepServices services;
    private final ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<Section, Button> sectionButtons = new EnumMap<>(Section.class);
    private Section currentSection = Section.GENERAL;

    public SettingsPage(SleepServices services) {
        this.services = services;
        root.getStyleClass().add("sleep-page");

        root.getChildren().addAll(
                label("CONFIGURAÇÕES", "sleep-eyebrow"),
                label("Configurações", "sleep-title"),
                label("Ajuste o launcher sem misturar opções globais com as configurações de cada instância.", "sleep-secondary")
        );

        VBox navigation = new VBox(5);
        navigation.getStyleClass().add("sleep-settings-nav");
        navigation.setMinWidth(176);
        navigation.setPrefWidth(176);
        navigation.setMaxWidth(176);
        for (Section section : Section.values()) {
            Button button = new Button(section.label);
            button.getStyleClass().add("sleep-settings-nav-item");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(e -> {
                showSection(section);
            });
            sectionButtons.put(section, button);
            navigation.getChildren().add(button);
        }

        contentHost.getStyleClass().add("sleep-settings-content");
        contentHost.setMinWidth(0);
        HBox.setHgrow(contentHost, Priority.ALWAYS);

        HBox body = new HBox(28, navigation, contentHost);
        body.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);
        root.getChildren().add(body);

        showSection(Section.GENERAL);
    }

    public Node root() {
        return root;
    }

    public void refresh() {
        if (currentSection == Section.ACCOUNTS) refreshAccounts();
    }

    public void showAccounts() {
        showSection(Section.ACCOUNTS);
    }

    private void showSection(Section section) {
        currentSection = section;
        sectionButtons.forEach((candidate, button) -> button.pseudoClassStateChanged(SELECTED, candidate == section));

        Node content = switch (section) {
            case GENERAL -> generalSection();
            case MINECRAFT -> minecraftSection();
            case JAVA -> javaSection();
            case ACCOUNTS -> accountsSection();
            case DOWNLOADS -> downloadsSection();
            case APPEARANCE -> appearanceSection();
            case ADVANCED -> advancedSection();
            case ABOUT -> aboutSection();
        };
        contentHost.getChildren().setAll(content);
    }

    private Node generalSection() {
        VBox box = sectionRoot("Geral", "Comportamento e dados do Sleep Launcher.");

        box.getChildren().add(sectionBlock(
                "Dados do launcher",
                services.directories().root().toString(),
                button("Abrir pasta de dados", false, this::openDataDirectory)
        ));

        box.getChildren().add(sectionBlock(
                "Inicialização",
                "O Sleep abre primeiro a interface e faz verificações de rede em segundo plano. Nenhum login é exigido para abrir o launcher.",
                null
        ));

        CheckBox richPresence = new CheckBox("Mostrar atividade no Discord");
        richPresence.setSelected(Boolean.TRUE.equals(services.settings().current().richPresenceEnabled()));
        richPresence.getStyleClass().add("sleep-check-box");
        richPresence.selectedProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue.equals(oldValue)) return;
            try {
                LauncherSettings current = services.settings().current();
                services.settings().update(current.withRichPresenceEnabled(newValue));
                services.richPresence().refresh();
            } catch (Exception e) {
                error("Não foi possível salvar Rich Presence", message(e));
            }
        });
        String discordStatus = services.richPresence().configured()
                ? "Ativo quando o Discord desktop estiver aberto. Mostra apenas o estado do launcher ou a versão em jogo."
                : "Rich Presence indisponível no momento.";
        VBox discordControls = new VBox(8, richPresence, label(discordStatus, "sleep-form-hint"));
        box.getChildren().add(sectionBlock(
                "Discord Rich Presence",
                "Exibe somente o estado essencial do Sleep, sem conta, RAM, Java ou outras informações desnecessárias.",
                discordControls
        ));
        return scroll(box);
    }

    private Node minecraftSection() {
        VBox box = sectionRoot("Minecraft", "Opções específicas de jogo ficam vinculadas à instância.");
        box.getChildren().add(sectionBlock(
                "Instâncias isoladas",
                "RAM, versão do Minecraft, loader, Java e argumentos avançados são editados em Instâncias → ••• → Editar instância.",
                null
        ));
        box.getChildren().add(sectionBlock(
                "Arquivos compartilhados",
                "Assets, bibliotecas e runtimes Java podem ser reaproveitados entre instâncias para evitar downloads duplicados.",
                null
        ));
        return scroll(box);
    }

    private Node javaSection() {
        VBox box = sectionRoot("Java", "Runtimes detectados e Java gerenciado pelo Sleep.");
        Button detect = button("Detectar Java", false, this::detectJava);
        box.getChildren().add(sectionBlock(
                "Runtimes disponíveis",
                "O Sleep procura runtimes existentes e baixa um runtime gerenciado quando a versão do Minecraft exigir.",
                detect
        ));
        box.getChildren().add(javaBox);
        detectJava();
        return scroll(box);
    }

    private Node accountsSection() {
        VBox box = sectionRoot("Contas", "Contas Microsoft usadas para iniciar o Minecraft.");
        Button add = button("Adicionar conta Microsoft", true, null);
        add.setOnAction(e -> login(add));
        box.getChildren().add(sectionBlock(
                "Microsoft",
                "No Windows, o refresh token é protegido com DPAPI no escopo do usuário.",
                add
        ));
        if (services.authentication().offlineTestEnabled()) {
            Button offline = button("Adicionar perfil offline", false, null);
            offline.setOnAction(e -> addOfflineTestProfile(offline));
            box.getChildren().add(sectionBlock(
                    "Perfil offline",
                    "Permite iniciar mundos locais sem uma conta Microsoft. Não autentica servidores online nem Realms.",
                    offline
            ));
        } else {
            box.getChildren().add(sectionBlock(
                    "Perfil offline",
                    "Desativado manualmente nesta execução.",
                    null
            ));
        }
        box.getChildren().add(accountsBox);
        refreshAccounts();
        return scroll(box);
    }

    private Node downloadsSection() {
        VBox box = sectionRoot("Downloads", "Concorrência da fila central de downloads.");
        LauncherSettings settings = services.settings().current();
        ComboBox<Integer> concurrency = new ComboBox<>();
        concurrency.getItems().setAll(2, 4, 6, 8, 12, 16);
        concurrency.setValue(settings.maximumConcurrentDownloads());
        concurrency.getStyleClass().add("sleep-combo");
        concurrency.setPrefWidth(140);
        concurrency.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue == null || newValue.equals(oldValue)) return;
            try {
                LauncherSettings current = services.settings().current();
                services.settings().update(new LauncherSettings(
                        current.schemaVersion(), current.selectedInstanceId(), current.selectedAccountId(),
                        newValue, current.animations(), current.updateChannel(), current.richPresenceEnabled()));
            } catch (Exception e) {
                error("Não foi possível salvar downloads", message(e));
            }
        });
        VBox control = new VBox(7, label("Downloads simultâneos", "sleep-form-label"), concurrency,
                label("A alteração entra em vigor ao reiniciar o Sleep.", "sleep-form-hint"));
        box.getChildren().add(sectionBlock("Fila de downloads", "Limite global usado por Minecraft, loaders e runtimes.", control));
        return scroll(box);
    }

    private Node appearanceSection() {
        VBox box = sectionRoot("Aparência", "Visual e movimento da interface.");
        LauncherSettings settings = services.settings().current();
        CheckBox animations = new CheckBox("Usar animações sutis");
        animations.setSelected(settings.animations());
        animations.getStyleClass().add("sleep-check-box");
        animations.selectedProperty().addListener((obs, oldValue, newValue) -> {
            try {
                LauncherSettings current = services.settings().current();
                services.settings().update(new LauncherSettings(
                        current.schemaVersion(), current.selectedInstanceId(), current.selectedAccountId(),
                        current.maximumConcurrentDownloads(), newValue, current.updateChannel(), current.richPresenceEnabled()));
            } catch (Exception e) {
                error("Não foi possível salvar aparência", message(e));
            }
        });
        VBox controls = new VBox(10, animations, label("Tema atual: Escuro", "sleep-form-hint"));
        box.getChildren().add(sectionBlock("Interface", "O Sleep usa uma interface escura e discreta.", controls));
        return scroll(box);
    }

    private Node advancedSection() {
        VBox box = sectionRoot("Avançado", "Ferramentas para diagnóstico e suporte.");
        Button diagnostics = button("Exportar diagnóstico", false, null);
        diagnostics.setOnAction(e -> exportDiagnostics(diagnostics));
        box.getChildren().add(sectionBlock(
                "Diagnóstico",
                "O ZIP não inclui tokens, cookies ou arquivos de credenciais.",
                diagnostics
        ));
        return scroll(box);
    }

    private Node aboutSection() {
        VBox box = sectionRoot("Sobre", "Informações do Sleep Launcher.");
        box.getChildren().add(sectionBlock(
                "Sleep Launcher " + SleepApplication.VERSION,
                "Java 21 · Windows desktop\nCanal: Stable",
                null
        ));
        return scroll(box);
    }

    private VBox sectionRoot(String title, String description) {
        VBox box = new VBox(15, label(title, "sleep-settings-title"), label(description, "sleep-secondary"));
        box.getStyleClass().add("sleep-settings-section");
        return box;
    }

    private Node sectionBlock(String title, String description, Node actionOrControl) {
        Label heading = label(title, "sleep-section-title");
        Label descriptionLabel = label(description, "sleep-secondary");
        descriptionLabel.setWrapText(true);
        VBox text = new VBox(4, heading, descriptionLabel);
        text.setMinWidth(0);

        if (actionOrControl instanceof Button button) {
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setMaxWidth(Region.USE_PREF_SIZE);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox block = new HBox(18, text, button);
            block.setAlignment(Pos.CENTER_LEFT);
            block.getStyleClass().addAll("sleep-settings-block", "sleep-settings-action-block");
            return block;
        }

        VBox block = new VBox(12, text);
        if (actionOrControl != null) block.getChildren().add(actionOrControl);
        block.getStyleClass().add("sleep-settings-block");
        return block;
    }

    private ScrollPane scroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("sleep-settings-scroll");
        return scroll;
    }

    private void refreshAccounts() {
        accountsBox.getChildren().clear();
        try {
            List<Account> list = services.authentication().accounts();
            if (list.isEmpty()) {
                accountsBox.getChildren().add(label("Nenhuma conta adicionada.", "sleep-secondary"));
                return;
            }
            String selected = services.settings().current().selectedAccountId();
            for (Account account : list) {
                Label name = label(account.username(), "sleep-instance-name");
                Label uuid = label((account.offline() ? "Perfil offline · " : "Microsoft · ") + account.minecraftUuid(), "sleep-form-hint");
                VBox info = new VBox(3, name, uuid);
                HBox.setHgrow(info, Priority.ALWAYS);

                Button choose = button(account.id().equals(selected) ? "Selecionada" : "Selecionar", false, null);
                choose.setDisable(account.id().equals(selected));
                choose.setOnAction(e -> {
                    try {
                        services.settings().selectAccount(account.id());
                        refreshAccounts();
                    } catch (Exception ex) {
                        error("Falha ao selecionar conta", message(ex));
                    }
                });

                Button remove = button("Remover", false, null);
                remove.getStyleClass().add("sleep-button-danger");
                remove.setOnAction(e -> remove(account));

                HBox row = new HBox(10, info, choose, remove);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("sleep-account-row");
                accountsBox.getChildren().add(row);
            }
        } catch (Exception e) {
            accountsBox.getChildren().add(label("Erro ao ler contas: " + message(e), "sleep-error-text"));
        }
    }

    private void login(Button button) {
        if (button == null) return;
        button.setDisable(true);
        button.setText("Aguardando navegador…");
        io.submit(() -> {
            try {
                var session = services.authentication().login();
                services.settings().selectAccount(session.account().id());
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Adicionar conta Microsoft");
                    refreshAccounts();
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Adicionar conta Microsoft");
                    Throwable cause = rootCause(e);
                    if (cause instanceof MinecraftAppRegistrationException registration) {
                        SleepDialogs.error(
                                root,
                                "Minecraft Services recusou o acesso",
                                "Microsoft, Xbox e XSTS foram autenticados. O Minecraft Services recusou o registro do Sleep Launcher.",
                                registration.diagnosticDetails()
                        );
                    } else if (cause instanceof MinecraftServicesLoginException servicesError) {
                        SleepDialogs.error(
                                root,
                                "Minecraft Services recusou o acesso",
                                "Microsoft, Xbox e XSTS foram autenticados, mas a etapa final do Minecraft Services falhou.",
                                servicesError.diagnosticDetails()
                        );
                    } else {
                        error("Falha na autenticação", message(e));
                    }
                });
            }
        });
    }

    private void addOfflineTestProfile(Button button) {
        SleepDialogs.promptTextAsync(
                root,
                "Criar perfil offline",
                "Escolha o nome usado para iniciar sessões locais.",
                "Nome",
                "SleepTest",
                "Nome do jogador",
                "Criar perfil",
                result -> result.ifPresent(value -> {
                    button.setDisable(true);
                    try {
                        Account account = services.authentication().addOfflineTestAccount(value);
                        services.settings().selectAccount(account.id());
                        refreshAccounts();
                    } catch (Exception e) {
                        error("Não foi possível criar o perfil offline", message(e));
                    } finally {
                        button.setDisable(false);
                    }
                })
        );
    }

    private void remove(Account account) {
        SleepDialogs.confirmAsync(
                root,
                "Remover conta?",
                "O perfil “" + account.username() + "” será removido somente deste computador.",
                "Remover",
                confirmed -> {
                    if (!confirmed) return;
                    try {
                        services.authentication().remove(account);
                        if (account.id().equals(services.settings().current().selectedAccountId())) {
                            services.settings().selectAccount(null);
                        }
                        refreshAccounts();
                    } catch (Exception e) {
                        error("Falha ao remover conta", message(e));
                    }
                }
        );
    }

    private void detectJava() {
        javaBox.getChildren().setAll(label("Procurando runtimes…", "sleep-secondary"));
        io.submit(() -> {
            List<JavaInstallation> list = services.javaManager().detectAll();
            Platform.runLater(() -> {
                javaBox.getChildren().clear();
                if (list.isEmpty()) {
                    javaBox.getChildren().add(label("Nenhum Java detectado. O Sleep baixará o necessário ao jogar.", "sleep-secondary"));
                } else {
                    for (JavaInstallation installation : list) {
                        Label title = label("Java " + installation.majorVersion() + " · " + installation.vendor(), "sleep-instance-name");
                        Label path = label(installation.executable().toString(), "sleep-form-hint");
                        VBox item = new VBox(3, title, path);
                        item.getStyleClass().add("sleep-java-row");
                        javaBox.getChildren().add(item);
                    }
                }
            });
        });
    }

    private void exportDiagnostics(Button button) {
        if (button == null) return;
        button.setDisable(true);
        button.setText("Exportando…");
        io.submit(() -> {
            try {
                Path output = services.directories().root().resolve("diagnostics")
                        .resolve("sleep-diagnostics-" + Instant.now().toEpochMilli() + ".zip");
                services.diagnostics().export(output);
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Exportar diagnóstico");
                    SleepDialogs.info(root, "Diagnóstico exportado", output.toString());
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    button.setDisable(false);
                    button.setText("Exportar diagnóstico");
                    error("Falha ao exportar diagnóstico", message(e));
                });
            }
        });
    }

    private void openDataDirectory() {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                throw new IllegalStateException("Abertura de pastas não está disponível neste sistema.");
            }
            Desktop.getDesktop().open(services.directories().root().toFile());
        } catch (Exception e) {
            error("Não foi possível abrir a pasta", message(e));
        }
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current;
    }

    private String message(Throwable throwable) {
        Throwable current = rootCause(throwable);
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }

    private void error(String header, String message) {
        SleepDialogs.error(root, header, message);
    }

    private VBox formGroup(String title, Node control) {
        Label fieldLabel = label(title, "sleep-form-label");
        VBox box = new VBox(6, fieldLabel, control);
        VBox.setVgrow(control, Priority.NEVER);
        return box;
    }

    private Label label(String text, String css) {
        Label label = new Label(text);
        label.getStyleClass().add(css);
        label.setWrapText(true);
        return label;
    }

    private Button button(String text, boolean primary, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-button", primary ? "sleep-button-primary" : "sleep-button-ghost");
        if (action != null) button.setOnAction(e -> action.run());
        return button;
    }

    @Override
    public void close() {
        io.shutdownNow();
    }

    private enum Section {
        GENERAL("Geral"),
        MINECRAFT("Minecraft"),
        JAVA("Java"),
        ACCOUNTS("Contas"),
        DOWNLOADS("Downloads"),
        APPEARANCE("Aparência"),
        ADVANCED("Avançado"),
        ABOUT("Sobre");

        private final String label;
        Section(String label) { this.label = label; }
    }
}
