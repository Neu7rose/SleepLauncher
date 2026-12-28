package dev.sleep.ui;

import dev.sleep.SleepServices;
import dev.sleep.ui.pages.HomePage;
import dev.sleep.ui.pages.InstancesPage;
import dev.sleep.ui.pages.LibraryPage;
import dev.sleep.ui.pages.SettingsPage;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;

public final class AppShell implements AutoCloseable {
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    private final BorderPane root = new BorderPane();
    private final StackPane host = new StackPane();
    private final Map<NavigationRoute, Node> pages = new EnumMap<>(NavigationRoute.class);
    private final Map<NavigationRoute, Button> buttons = new EnumMap<>(NavigationRoute.class);
    private final SleepServices services;
    private final HomePage home;
    private final LibraryPage library;
    private final InstancesPage instances;
    private final SettingsPage settings;

    public AppShell(String version, SleepServices services) {
        this.services = services;
        library = new LibraryPage(services);
        instances = new InstancesPage(services);
        settings = new SettingsPage(services);
        home = new HomePage(
                services,
                () -> navigateFromAction(NavigationRoute.INSTANCES),
                () -> {
                    settings.showAccounts();
                    navigateFromAction(NavigationRoute.SETTINGS);
                });

        pages.put(NavigationRoute.HOME, home.root());
        pages.put(NavigationRoute.LIBRARY, library.root());
        pages.put(NavigationRoute.INSTANCES, instances.root());
        pages.put(NavigationRoute.SETTINGS, settings.root());

        root.getStyleClass().add("sleep-app-shell");
        root.setLeft(sidebar(version));
        root.setCenter(host);
        navigate(NavigationRoute.HOME);
    }

    public Node root() { return root; }

    private Node sidebar(String version) {
        VBox side = new VBox(8);
        side.getStyleClass().add("sleep-sidebar");
        side.setPrefWidth(220);
        side.setPadding(new Insets(28, 16, 18, 16));

        Label logo = new Label("SLEEP");
        logo.getStyleClass().add("sleep-brand");
        logo.setMaxWidth(Double.MAX_VALUE);
        logo.setAlignment(Pos.CENTER);

        Region gap = new Region();
        gap.setPrefHeight(22);
        side.getChildren().addAll(logo, gap);

        nav(side, NavigationRoute.HOME, "Início");
        nav(side, NavigationRoute.LIBRARY, "Biblioteca");
        nav(side, NavigationRoute.INSTANCES, "Instâncias");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        side.getChildren().add(spacer);

        Label v = new Label("v" + version);
        v.getStyleClass().add("sleep-version");
        side.getChildren().add(v);
        nav(side, NavigationRoute.SETTINGS, "Configurações");
        return side;
    }

    private void nav(VBox side, NavigationRoute route, String title) {
        Button button = new Button(title);
        button.getStyleClass().add("sleep-navigation-item");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(e -> navigateFromAction(route));
        buttons.put(route, button);
        side.getChildren().add(button);
    }

    private void navigateFromAction(NavigationRoute route) {
        Node current = host.getChildren().isEmpty() ? null : host.getChildren().getFirst();
        navigate(route);
    }

    public void openAccounts() {
        settings.showAccounts();
        navigate(NavigationRoute.SETTINGS);
    }

    public void navigate(NavigationRoute route) {
        if (route == NavigationRoute.HOME) home.refresh();
        if (route == NavigationRoute.LIBRARY) library.refresh();
        if (route == NavigationRoute.INSTANCES) instances.refresh();
        if (route == NavigationRoute.SETTINGS) settings.refresh();
        Node page = pages.get(route);
        if (page == null) return;
        host.getChildren().setAll(page);
        buttons.forEach((r, b) -> b.pseudoClassStateChanged(SELECTED, r == route));
    }

    @Override
    public void close() {
        home.close();
        instances.close();
        settings.close();
        pages.clear();
        buttons.clear();
    }
}
