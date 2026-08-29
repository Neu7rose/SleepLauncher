package dev.sleep;

import dev.sleep.ui.AppShell;
import dev.sleep.ui.window.WindowChrome;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.net.URL;
import java.util.Objects;

public final class SleepApplication extends Application {
    public static final String VERSION = BuildInfo.VERSION;

    private AppShell shell;
    private SleepServices services;

    @Override
    public void start(Stage stage) throws Exception {
        Platform.setImplicitExit(true);
        services = new SleepServices();
        shell = new AppShell(VERSION, services);

        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Sleep Launcher");
        stage.setMinWidth(960);
        stage.setMinHeight(620);

        WindowChrome chrome = new WindowChrome(stage, shell.root());
        Scene scene = new Scene(chrome.root(), 1280, 760);
        URL stylesheet = Objects.requireNonNull(
                SleepApplication.class.getResource("/styles/sleep-theme.css"),
                "sleep-theme.css not found"
        );
        scene.getStylesheets().add(stylesheet.toExternalForm());
        chrome.attach(scene);

        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (shell != null) shell.close();
        if (services != null) services.close();
    }

    public static void main(String[] args) {
        launch(args);
        // JavaFX has finished. Force the launcher JVM to terminate even if a third-party
        // library left a non-daemon helper thread behind. Child Minecraft processes are
        // separate OS processes and are not terminated by this.
        System.exit(0);
    }
}
