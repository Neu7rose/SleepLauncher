package dev.sleep.ui.window;

import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;

public final class WindowChrome {
    private static final double RESIZE_MARGIN = 6.0;

    private final Stage stage;
    private final StackPane root = new StackPane();
    private final VBox frame = new VBox();
    private final Label maximizeGlyph = new Label("□");

    private double dragOffsetX;
    private double dragOffsetY;

    private ResizeMode resizeMode = ResizeMode.NONE;
    private double pressScreenX;
    private double pressScreenY;
    private double pressX;
    private double pressY;
    private double pressWidth;
    private double pressHeight;

    public WindowChrome(Stage stage, Node content) {
        this.stage = Objects.requireNonNull(stage, "stage");
        Objects.requireNonNull(content, "content");

        root.getStyleClass().add("sleep-window-root");
        frame.getStyleClass().add("sleep-window-frame");
        frame.getChildren().addAll(createTitleBar(), content);
        VBox.setVgrow(content, Priority.ALWAYS);
        root.getChildren().add(frame);

        stage.maximizedProperty().addListener((obs, oldValue, maximized) ->
                maximizeGlyph.setText(maximized ? "❐" : "□"));
    }

    public StackPane root() {
        return root;
    }

    public void attach(Scene scene) {
        Objects.requireNonNull(scene, "scene");

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            if (stage.isMaximized()) {
                resizeMode = ResizeMode.NONE;
                scene.setCursor(Cursor.DEFAULT);
                return;
            }
            resizeMode = modeAt(event.getSceneX(), event.getSceneY(), scene.getWidth(), scene.getHeight());
            scene.setCursor(resizeMode.cursor());
        });

        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (resizeMode == ResizeMode.NONE || stage.isMaximized()) {
                return;
            }
            pressScreenX = event.getScreenX();
            pressScreenY = event.getScreenY();
            pressX = stage.getX();
            pressY = stage.getY();
            pressWidth = stage.getWidth();
            pressHeight = stage.getHeight();
            event.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (resizeMode == ResizeMode.NONE || stage.isMaximized()) {
                return;
            }
            resize(event.getScreenX() - pressScreenX, event.getScreenY() - pressScreenY);
            event.consume();
        });
    }

    private Node createTitleBar() {
        HBox bar = new HBox();
        bar.getStyleClass().add("sleep-titlebar");
        bar.setAlignment(Pos.CENTER_LEFT);

        HBox dragArea = new HBox(9);
        dragArea.getStyleClass().add("sleep-titlebar-drag");
        dragArea.setAlignment(Pos.CENTER_LEFT);

        Label mark = new Label("S");
        mark.getStyleClass().add("sleep-titlebar-mark");
        Label title = new Label("Sleep Launcher");
        title.getStyleClass().add("sleep-titlebar-title");
        dragArea.getChildren().addAll(mark, title);
        HBox.setHgrow(dragArea, Priority.ALWAYS);

        dragArea.setOnMousePressed(event -> {
            if (event.getClickCount() == 2) {
                toggleMaximize();
                return;
            }
            if (!stage.isMaximized()) {
                dragOffsetX = event.getScreenX() - stage.getX();
                dragOffsetY = event.getScreenY() - stage.getY();
            }
        });

        dragArea.setOnMouseDragged(event -> {
            if (stage.isMaximized()) {
                return;
            }
            stage.setX(event.getScreenX() - dragOffsetX);
            stage.setY(event.getScreenY() - dragOffsetY);
        });

        Button minimize = windowButton("—", "sleep-window-button");
        minimize.setOnAction(event -> stage.setIconified(true));

        Button maximize = new Button();
        maximize.setGraphic(maximizeGlyph);
        maximize.getStyleClass().addAll("sleep-window-button", "sleep-window-maximize");
        maximize.setFocusTraversable(false);
        maximize.setOnAction(event -> toggleMaximize());

        Button close = windowButton("×", "sleep-window-close");
        close.setOnAction(event -> stage.close());

        bar.getChildren().addAll(dragArea, minimize, maximize, close);
        return bar;
    }

    private Button windowButton(String text, String extraClass) {
        Button button = new Button(text);
        button.getStyleClass().addAll("sleep-window-button", extraClass);
        button.setFocusTraversable(false);
        return button;
    }

    private void toggleMaximize() {
        stage.setMaximized(!stage.isMaximized());
    }

    private ResizeMode modeAt(double x, double y, double width, double height) {
        boolean left = x <= RESIZE_MARGIN;
        boolean right = x >= width - RESIZE_MARGIN;
        boolean top = y <= RESIZE_MARGIN;
        boolean bottom = y >= height - RESIZE_MARGIN;

        if (left && top) return ResizeMode.NW;
        if (right && top) return ResizeMode.NE;
        if (left && bottom) return ResizeMode.SW;
        if (right && bottom) return ResizeMode.SE;
        if (left) return ResizeMode.W;
        if (right) return ResizeMode.E;
        if (top) return ResizeMode.N;
        if (bottom) return ResizeMode.S;
        return ResizeMode.NONE;
    }

    private void resize(double dx, double dy) {
        switch (resizeMode) {
            case E -> stage.setWidth(Math.max(stage.getMinWidth(), pressWidth + dx));
            case S -> stage.setHeight(Math.max(stage.getMinHeight(), pressHeight + dy));
            case SE -> {
                stage.setWidth(Math.max(stage.getMinWidth(), pressWidth + dx));
                stage.setHeight(Math.max(stage.getMinHeight(), pressHeight + dy));
            }
            case W -> resizeWest(dx);
            case N -> resizeNorth(dy);
            case NW -> {
                resizeWest(dx);
                resizeNorth(dy);
            }
            case NE -> {
                stage.setWidth(Math.max(stage.getMinWidth(), pressWidth + dx));
                resizeNorth(dy);
            }
            case SW -> {
                resizeWest(dx);
                stage.setHeight(Math.max(stage.getMinHeight(), pressHeight + dy));
            }
            default -> { }
        }
    }

    private void resizeWest(double dx) {
        double width = pressWidth - dx;
        if (width < stage.getMinWidth()) return;
        stage.setX(pressX + dx);
        stage.setWidth(width);
    }

    private void resizeNorth(double dy) {
        double height = pressHeight - dy;
        if (height < stage.getMinHeight()) return;
        stage.setY(pressY + dy);
        stage.setHeight(height);
    }

    private enum ResizeMode {
        NONE(Cursor.DEFAULT), N(Cursor.N_RESIZE), S(Cursor.S_RESIZE), E(Cursor.E_RESIZE), W(Cursor.W_RESIZE),
        NE(Cursor.NE_RESIZE), NW(Cursor.NW_RESIZE), SE(Cursor.SE_RESIZE), SW(Cursor.SW_RESIZE);

        private final Cursor cursor;
        ResizeMode(Cursor cursor) { this.cursor = cursor; }
        Cursor cursor() { return cursor; }
    }
}
