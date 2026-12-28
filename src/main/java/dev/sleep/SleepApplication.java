package dev.sleep;

import dev.sleep.ui.CompactHome;
import dev.sleep.update.UpdateDialog;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import javafx.scene.paint.Color;
import java.util.Objects;

public final class SleepApplication extends Application {
    public static final String VERSION = BuildInfo.VERSION;

    private CompactHome shell;
    private SleepServices services;

    @Override
    public void start(Stage stage) throws Exception {
        Platform.setImplicitExit(true);
        services = new SleepServices();
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setTitle("Sleep Launcher");
        stage.setMinWidth(540);
        stage.setMinHeight(340);
        shell = new CompactHome(stage, services);
        Scene scene = new Scene(shell.root(), 540, 340, Color.TRANSPARENT);
        scene.getStylesheets().add(Objects.requireNonNull(
                SleepApplication.class.getResource("/styles/compact.css")).toExternalForm());
        stage.setScene(scene);
        stage.show();
        var bounds = javafx.stage.Screen.getPrimary().getVisualBounds();
        stage.setX(bounds.getMinX() + (bounds.getWidth() - stage.getWidth()) / 2);
        stage.setY(bounds.getMinY() + (bounds.getHeight() - stage.getHeight()) / 2);
        shell.root().requestFocus();
        UpdateDialog.onStartup(stage, services);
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
