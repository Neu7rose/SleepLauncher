package dev.sleep.ui.dialog;

import dev.sleep.SleepApplication;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.net.URL;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class SleepDialogs {
    private SleepDialogs() { }

    public static <T> Dialog<T> decorate(Dialog<T> dialog, Node owner) {
        Objects.requireNonNull(dialog, "dialog");
        dialog.initStyle(StageStyle.TRANSPARENT);
        dialog.initModality(Modality.WINDOW_MODAL);
        Window window = owner == null || owner.getScene() == null ? null : owner.getScene().getWindow();
        if (window != null) dialog.initOwner(window);

        DialogPane pane = dialog.getDialogPane();
        pane.getStyleClass().add("sleep-dialog");
        URL css = SleepApplication.class.getResource("/styles/sleep-theme.css");
        if (css != null && !pane.getStylesheets().contains(css.toExternalForm())) {
            pane.getStylesheets().add(css.toExternalForm());
        }
        dialog.setOnShown(event -> {
            if (pane.getScene() != null) pane.getScene().setFill(Color.TRANSPARENT);
        });
        return dialog;
    }

    public static void styleActionButtons(Dialog<?> dialog) {
        for (ButtonType type : dialog.getDialogPane().getButtonTypes()) {
            Node node = dialog.getDialogPane().lookupButton(type);
            if (!(node instanceof Button button)) continue;
            button.getStyleClass().add("sleep-dialog-button");
            if (isDestructive(button.getText())) {
                button.getStyleClass().add("sleep-dialog-button-danger");
                continue;
            }
            ButtonBar.ButtonData data = type.getButtonData();
            if (data == ButtonBar.ButtonData.OK_DONE || data == ButtonBar.ButtonData.YES) {
                button.getStyleClass().add("sleep-dialog-button-primary");
            } else {
                button.getStyleClass().add("sleep-dialog-button-secondary");
            }
        }
    }

    public static void error(Node owner, String header, String message) {
        showMessage(owner, "ERRO", header, message, null, "sleep-dialog-tone-error");
    }

    public static void error(Node owner, String header, String message, String details) {
        showMessage(owner, "ERRO", header, message, details, "sleep-dialog-tone-error");
    }

    public static void info(Node owner, String header, String message) {
        showMessage(owner, "INFORMAÇÃO", header, message, null, "sleep-dialog-tone-info");
    }

    private static void showMessage(
            Node owner,
            String tone,
            String header,
            String message,
            String details,
            String toneStyle) {
        StackPane host = findModalHost(owner);
        if (host != null) {
            showInWindowMessage(host, tone, header, message, details, toneStyle);
            return;
        }
        showFallbackDialog(owner, tone, header, message, details, toneStyle);
    }

    private static StackPane findModalHost(Node owner) {
        if (owner == null || owner.getScene() == null) return null;
        Parent sceneRoot = owner.getScene().getRoot();
        if (sceneRoot instanceof StackPane stack && stack.getStyleClass().contains("sleep-window-root")) {
            return stack;
        }
        return null;
    }

    private static void showInWindowMessage(
            StackPane host,
            String tone,
            String header,
            String message,
            String details,
            String toneStyle) {
        Label toneLabel = new Label(tone);
        toneLabel.getStyleClass().addAll("sleep-dialog-tone", toneStyle);

        Label heading = new Label(header == null || header.isBlank() ? "Ocorreu um problema" : header);
        heading.getStyleClass().add("sleep-dialog-title");
        heading.setWrapText(true);

        Label body = new Label(normalizeMessage(message));
        body.getStyleClass().add("sleep-dialog-message");
        body.setWrapText(true);
        body.setMaxWidth(500);

        Label detailsLabel = new Label(details == null || details.isBlank() ? normalizeMessage(message) : details);
        detailsLabel.getStyleClass().add("sleep-dialog-details-text");
        detailsLabel.setWrapText(true);
        detailsLabel.setMaxWidth(500);

        ScrollPane detailsScroll = new ScrollPane(detailsLabel);
        detailsScroll.setFitToWidth(true);
        detailsScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailsScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        detailsScroll.setPrefViewportHeight(112);
        detailsScroll.setMaxHeight(145);
        detailsScroll.getStyleClass().add("sleep-modal-details-scroll");
        detailsScroll.setVisible(false);
        detailsScroll.setManaged(false);

        boolean hasDetails = details != null && !details.isBlank() && !details.equals(message);
        Button detailsButton = dialogButton("Ver detalhes", false, false);
        detailsButton.setVisible(hasDetails);
        detailsButton.setManaged(hasDetails);

        Button ok = dialogButton("OK", true, false);
        ok.setDefaultButton(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(8, spacer, detailsButton, ok);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getStyleClass().add("sleep-modal-actions");

        VBox card = new VBox(12, toneLabel, heading, body, detailsScroll, actions);
        prepareCard(card, 520);

        StackPane overlay = overlay(card);
        Runnable close = () -> host.getChildren().remove(overlay);
        ok.setOnAction(event -> close.run());
        detailsButton.setOnAction(event -> {
            boolean open = !detailsScroll.isVisible();
            detailsScroll.setVisible(open);
            detailsScroll.setManaged(open);
            detailsButton.setText(open ? "Ocultar detalhes" : "Ver detalhes");
        });
        overlay.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE || event.getCode() == KeyCode.ENTER) {
                close.run();
                event.consume();
            }
        });
        host.getChildren().add(overlay);
        overlay.requestFocus();
    }

    public static void confirmAsync(
            Node owner,
            String header,
            String message,
            String actionText,
            Consumer<Boolean> callback) {
        Objects.requireNonNull(callback, "callback");
        StackPane host = findModalHost(owner);
        if (host == null) {
            callback.accept(confirm(owner, header, message, actionText));
            return;
        }

        Label tone = new Label("CONFIRMAR");
        tone.getStyleClass().addAll("sleep-dialog-tone", "sleep-dialog-tone-warning");
        Label heading = new Label(header);
        heading.getStyleClass().add("sleep-dialog-title");
        heading.setWrapText(true);
        Label body = new Label(normalizeMessage(message));
        body.getStyleClass().add("sleep-dialog-message");
        body.setWrapText(true);
        body.setMaxWidth(460);

        Button cancel = dialogButton("Cancelar", false, false);
        Button action = dialogButton(actionText, !isDestructive(actionText), isDestructive(actionText));
        action.setDefaultButton(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(8, spacer, cancel, action);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getStyleClass().add("sleep-modal-actions");

        VBox card = new VBox(12, tone, heading, body, actions);
        prepareCard(card, 480);
        StackPane overlay = overlay(card);

        Consumer<Boolean> finish = accepted -> {
            host.getChildren().remove(overlay);
            callback.accept(accepted);
        };
        cancel.setOnAction(e -> finish.accept(false));
        action.setOnAction(e -> finish.accept(true));
        overlay.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                finish.accept(false);
                e.consume();
            }
        });
        host.getChildren().add(overlay);
        action.requestFocus();
    }

    public static void formAsync(
            Node owner,
            String header,
            Node content,
            double width,
            double maxHeight,
            String actionText,
            Consumer<Boolean> callback) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(callback, "callback");
        StackPane host = findModalHost(owner);
        if (host == null) {
            callback.accept(showFallbackForm(owner, header, content, width, actionText));
            return;
        }

        Label heading = new Label(header);
        heading.getStyleClass().add("sleep-dialog-title");
        heading.setWrapText(true);

        Button cancel = dialogButton("Cancelar", false, false);
        Button action = dialogButton(actionText, !isDestructive(actionText), isDestructive(actionText));
        action.setDefaultButton(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(8, spacer, cancel, action);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getStyleClass().add("sleep-modal-actions");

        VBox card = new VBox(14, heading, content, actions);
        card.getStyleClass().add("sleep-form-modal-card");
        prepareCard(card, width);
        StackPane overlay = overlay(card);

        Consumer<Boolean> finish = accepted -> {
            host.getChildren().remove(overlay);
            callback.accept(accepted);
        };
        cancel.setOnAction(e -> finish.accept(false));
        action.setOnAction(e -> finish.accept(true));
        overlay.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                finish.accept(false);
                e.consume();
            }
        });
        host.getChildren().add(overlay);
        content.requestFocus();
    }

    public static void promptTextAsync(
            Node owner,
            String header,
            String description,
            String fieldLabel,
            String initialValue,
            String prompt,
            String actionText,
            Consumer<Optional<String>> callback) {
        TextField field = new TextField(initialValue == null ? "" : initialValue);
        field.setPromptText(prompt);
        field.getStyleClass().add("sleep-field");
        field.setMaxWidth(Double.MAX_VALUE);

        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("sleep-dialog-message");
        descriptionLabel.setWrapText(true);

        Label formLabel = new Label(fieldLabel);
        formLabel.getStyleClass().add("sleep-form-label");
        VBox group = new VBox(6, formLabel, field);
        VBox content = new VBox(12, descriptionLabel, group);
        content.getStyleClass().add("sleep-dialog-content");

        formAsync(owner, header, content, 430, 340, actionText, accepted -> {
            if (!accepted) callback.accept(Optional.empty());
            else callback.accept(Optional.of(field.getText()));
        });
        field.requestFocus();
        field.selectAll();
    }

    public static boolean confirm(Node owner, String header, String message, String actionText) {
        ButtonType action = new ButtonType(actionText, ButtonBar.ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        decorate(dialog, owner);
        DialogPane pane = dialog.getDialogPane();
        pane.setHeader(null);
        pane.setGraphic(null);
        pane.getButtonTypes().setAll(ButtonType.CANCEL, action);

        Label tone = new Label("CONFIRMAR");
        tone.getStyleClass().addAll("sleep-dialog-tone", "sleep-dialog-tone-warning");
        Label heading = new Label(header);
        heading.getStyleClass().add("sleep-dialog-title");
        heading.setWrapText(true);
        Label body = new Label(message);
        body.getStyleClass().add("sleep-dialog-message");
        body.setWrapText(true);
        body.setMaxWidth(430);
        VBox content = new VBox(13, tone, heading, body);
        content.getStyleClass().add("sleep-dialog-custom-content");
        content.setPrefWidth(430);
        pane.setContent(content);

        styleActionButtons(dialog);
        Optional<ButtonType> result = dialog.showAndWait();
        return result.isPresent() && result.get() == action;
    }

    private static boolean showFallbackForm(Node owner, String header, Node content, double width, String actionText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        decorate(dialog, owner);
        ButtonType action = new ButtonType(actionText, ButtonBar.ButtonData.OK_DONE);
        DialogPane pane = dialog.getDialogPane();
        pane.setHeaderText(header);
        pane.getButtonTypes().setAll(ButtonType.CANCEL, action);
        pane.setContent(content);
        pane.setPrefWidth(width);
        styleActionButtons(dialog);
        return dialog.showAndWait().filter(action::equals).isPresent();
    }

    private static void showFallbackDialog(
            Node owner,
            String tone,
            String header,
            String message,
            String details,
            String toneStyle) {
        Dialog<ButtonType> dialog = new Dialog<>();
        decorate(dialog, owner);
        DialogPane pane = dialog.getDialogPane();
        pane.setHeader(null);
        pane.setGraphic(null);
        pane.getButtonTypes().setAll(ButtonType.OK);

        Label toneLabel = new Label(tone);
        toneLabel.getStyleClass().addAll("sleep-dialog-tone", toneStyle);
        Label heading = new Label(header == null || header.isBlank() ? "Ocorreu um problema" : header);
        heading.getStyleClass().add("sleep-dialog-title");
        heading.setWrapText(true);
        Label body = new Label(normalizeMessage(message));
        body.getStyleClass().add("sleep-dialog-message");
        body.setWrapText(true);
        body.setMaxWidth(440);

        VBox content = new VBox(13, toneLabel, heading, body);
        if (details != null && !details.isBlank()) {
            Label detailsLabel = new Label(details);
            detailsLabel.getStyleClass().add("sleep-dialog-details-text");
            detailsLabel.setWrapText(true);
            ScrollPane detailsScroll = new ScrollPane(detailsLabel);
            detailsScroll.setFitToWidth(true);
            detailsScroll.setPrefViewportHeight(110);
            detailsScroll.setMaxHeight(140);
            detailsScroll.getStyleClass().add("sleep-modal-details-scroll");
            content.getChildren().add(detailsScroll);
        }
        content.getStyleClass().add("sleep-dialog-custom-content");
        content.setPrefWidth(440);
        pane.setContent(content);
        styleActionButtons(dialog);
        dialog.showAndWait();
    }

    private static Button dialogButton(String text, boolean primary, boolean destructive) {
        Button button = new Button(text);
        button.getStyleClass().add("sleep-dialog-button");
        if (destructive) button.getStyleClass().add("sleep-dialog-button-danger");
        else if (primary) button.getStyleClass().add("sleep-dialog-button-primary");
        else button.getStyleClass().add("sleep-dialog-button-secondary");
        button.setFocusTraversable(true);
        return button;
    }

    private static boolean isDestructive(String actionText) {
        if (actionText == null) return false;
        String text = actionText.toLowerCase();
        return text.contains("remover") || text.contains("excluir") || text.contains("apagar");
    }

    private static void prepareCard(VBox card, double width) {
        card.getStyleClass().add("sleep-modal-card");
        card.setPrefWidth(width);
        card.setMinWidth(Math.min(width, 360));
        card.setMaxWidth(width);
        // A StackPane normally stretches resizable children. Capping the card at its
        // computed preferred height keeps compact dialogs compact instead of creating
        // the large empty panels seen in earlier builds.
        card.setMaxHeight(Region.USE_PREF_SIZE);
    }

    private static StackPane overlay(Node card) {
        StackPane overlay = new StackPane(card);
        overlay.getStyleClass().add("sleep-modal-overlay");
        overlay.setAlignment(Pos.CENTER);
        overlay.setPickOnBounds(true);
        overlay.setFocusTraversable(true);
        return overlay;
    }

    private static String normalizeMessage(String message) {
        if (message == null || message.isBlank()) return "Nenhum detalhe adicional foi informado.";
        return message.strip();
    }
}
