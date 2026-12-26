
package View;

import java.util.List;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import java.util.Optional;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import Model.SurpriseEvent;

/**
 * Game-themed surprise event and selection dialogs.
 *
 * MVC Component: View
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public final class SurpriseDialog {

	private static final String INK = "-surprise-ink";
	private static final String MUTED = "-surprise-muted";
	private static final String PINK = "-surprise-accent";
    private static final String BORDER = "-surprise-border";

    private SurpriseDialog() {
    }

/**
 * Displays an animated card for a selected surprise event.
 */
public static void show(
        SurpriseEvent event,
        String message,
        Window owner) {

    Dialog<ButtonType> dialog = new Dialog<>();

    configureDialog(dialog, owner);

    DialogPane pane = dialog.getDialogPane();

    pane.setId("animated-surprise-dialog");

    Label eyebrow = createEyebrow(
            "GIRAFFES LUDO | SPECIAL EVENT");

    Label heading = createHeading(
            "Mystery Card");

    Label subtitle = createSubtitle(
            "Revealing your surprise...");

    SurpriseCardView card =
            new SurpriseCardView(
                    event, message, PopupTheme.from(owner));
    if (LargeText.isEnabledFor(owner)) {
        card.setMinSize(350, 340);
        card.setPrefSize(350, 340);
        card.setMaxSize(350, 340);
    }

    VBox content = new VBox(
            16,
            eyebrow,
            heading,
            card,
            subtitle);

    content.setAlignment(Pos.CENTER);

    content.setPadding(
            new Insets(12, 12, 18, 12));

    pane.setContent(content);

    ButtonType continueType = new ButtonType(
            "Continue",
            ButtonBar.ButtonData.OK_DONE);

    pane.getButtonTypes().add(continueType);

    Button continueButton =
            (Button) pane.lookupButton(continueType);

    configureButton(continueButton);

    continueButton.setDisable(true);

    // Preserve the existing dialog positioning.
    var previousOnShown = dialog.getOnShown();

    dialog.setOnShown(action -> {

        if (previousOnShown != null) {
            previousOnShown.handle(action);
        }

        card.playReveal(() -> {

            heading.setText("Surprise Revealed!");

            subtitle.setText(
                    "Continue to apply your surprise");

            continueButton.setDisable(false);
        });
    });

    // Prevent closing the card during its reveal.
    dialog.setOnCloseRequest(action -> {

        if (!card.isRevealed()) {
            action.consume();
        }
    });

    showWithBackdrop(dialog, owner);
}


    /**
     * Displays a surprise event notification.
     */
    public static void show(String message, Window owner) {

        Dialog<ButtonType> dialog = new Dialog<>();

        configureDialog(dialog, owner);

        DialogPane pane = dialog.getDialogPane();

        Label eyebrow = createEyebrow(
                "GIRAFFES LUDO | SPECIAL EVENT");

        Label symbol = createSymbol();

        Label title = createHeading("Surprise!");

        Label subtitle = createSubtitle(
                "Special square event");

        Label eventMessage = new Label(message);

        eventMessage.setWrapText(true);
        eventMessage.setMaxWidth(370);
        eventMessage.setAlignment(Pos.CENTER);

        eventMessage.setStyle(
                "-fx-font-size: 15px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-alignment: center;"
                + "-fx-text-fill: " + INK + ";");

        VBox messageCard = new VBox(eventMessage);

        messageCard.setAlignment(Pos.CENTER);
        messageCard.setPadding(new Insets(20));
        messageCard.setMaxWidth(Double.MAX_VALUE);

        messageCard.setStyle(
                "-fx-background-color: -surprise-message;"
                + "-fx-background-radius: 16;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 16;");

        VBox content = new VBox(
                14,
                eyebrow,
                symbol,
                title,
                subtitle,
                messageCard);

        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(18, 12, 18, 12));

        pane.setContent(content);

        ButtonType continueType = new ButtonType(
                "Continue",
                ButtonBar.ButtonData.OK_DONE);

        pane.getButtonTypes().add(continueType);

        Button continueButton =
                (Button) pane.lookupButton(continueType);

        configureButton(continueButton);

        showWithBackdrop(dialog, owner);
    }

    /**
     * Displays a mandatory opponent or piece selection.
     */
    public static String choose(
            String title,
            List<String> options,
            Window owner) {

        if (options == null || options.isEmpty()) {

            throw new IllegalArgumentException(
                    "At least one option is required.");
        }

        Dialog<String> dialog = new Dialog<>();

        configureDialog(dialog, owner);

        DialogPane pane = dialog.getDialogPane();

        Label eyebrow = createEyebrow(
                "GIRAFFES LUDO | SPECIAL EVENT");

        Label symbol = createSymbol();

        Label heading = createHeading(title);

        Label subtitle = createSubtitle(
                "Select an available option");

        ComboBox<String> choice = new ComboBox<>();

        choice.getItems().addAll(options);
        choice.setPromptText("Choose an option");

        choice.setMaxWidth(Double.MAX_VALUE);
        choice.setMinHeight(46);

        choice.getStyleClass().add("setup-count");

        choice.setStyle(
                "-fx-font-size: 15px;"
                + "-fx-accent: -surprise-focus;"
                + "-fx-focus-color: -surprise-focus;"
                + "-fx-faint-focus-color: transparent;");

        VBox content = new VBox(
                14,
                eyebrow,
                symbol,
                heading,
                subtitle,
                choice);

        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(18, 12, 18, 12));

        pane.setContent(content);

        ButtonType continueType = new ButtonType(
                "Continue",
                ButtonBar.ButtonData.OK_DONE);

        pane.getButtonTypes().add(continueType);

        Button continueButton =
                (Button) pane.lookupButton(continueType);

        configureButton(continueButton);

        // Preserve mandatory selection behavior.
        continueButton.disableProperty().bind(
                choice.valueProperty().isNull());

        boolean[] confirmed = {false};

        continueButton.addEventFilter(
                ActionEvent.ACTION,
                event -> confirmed[0] = true);

        dialog.setOnCloseRequest(event -> {

            if (!confirmed[0]) {
                event.consume();
            }
        });

        dialog.setResultConverter(button ->
                button == continueType
                        ? choice.getValue()
                        : null);
        return showWithBackdrop(dialog, owner).orElseThrow(
                () -> new IllegalStateException(
                        "A valid selection is required."));
    }

    /**
     * Shared visual configuration for all surprise dialogs.
     */
    private static void configureDialog(
            Dialog<?> dialog,
            Window owner) {

        dialog.setTitle("Giraffes Ludo - Surprise");

        dialog.initStyle(StageStyle.TRANSPARENT);

        dialog.initModality(Modality.APPLICATION_MODAL);

        dialog.setResizable(false);

        if (owner != null) {
            dialog.initOwner(owner);
        }

        DialogPane pane = dialog.getDialogPane();

        pane.setPrefWidth(460);
        pane.setMinWidth(460);

        pane.getStylesheets().add(
                SurpriseDialog.class
                        .getResource("/styles/game.css")
                        .toExternalForm());

        GameThemeStyler.apply(
                pane,
                GameThemeStyler.themeOf(owner),
                GameThemeStyler.highContrastOf(owner));

        PopupTheme colors = PopupTheme.from(owner);

        pane.setStyle(
                pane.getStyle()
                + "-surprise-ink: " + colors.text("#592A42") + ";"
                + "-surprise-muted: " + colors.muted("#906B7D") + ";"
                + "-surprise-accent: " + colors.muted("#B47794") + ";"
                + "-surprise-border: " + colors.border("#F3D5E2") + ";"
                + "-surprise-message: " + colors.soft("#FFF3F8") + ";"
                + "-surprise-badge: " + colors.soft("#FCE7F0") + ";"
                + "-surprise-focus: " + colors.primary("#B76B91") + ";"
                + "-fx-background-color: "
                + colors.surface("#FFFFFF") + ";"
                + "-fx-background-radius: 24;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 24;"
                + "-fx-border-width: 1.3;"
                + "-fx-padding: 22;"
                + "-fx-font-family: 'Nunito';");

        dialog.setOnShowing(event -> {

            if (pane.getScene() != null) {

                pane.getScene().setFill(
                        Color.TRANSPARENT);
            }
        });

        dialog.setOnShown(event -> {

            if (owner != null
                    && pane.getScene() != null) {

                Window popup =
                        pane.getScene().getWindow();

                popup.setX(
                        owner.getX()
                        + (owner.getWidth()
                        - popup.getWidth()) / 2);

                popup.setY(
                        owner.getY()
                        + (owner.getHeight()
                        - popup.getHeight()) / 2);
            }
        });
    }

    private static Label createEyebrow(String text) {

        Label label = new Label(text);

        label.setStyle(
                "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + PINK + ";");

        return label;
    }

    private static Label createSymbol() {

        Label symbol = new Label("🎁");

        symbol.setMinSize(72, 72);
        symbol.setMaxSize(72, 72);
        symbol.setAlignment(Pos.CENTER);

        symbol.setStyle(
                "-fx-font-size: 36px;"
                + "-fx-background-color: -surprise-badge;"
                + "-fx-background-radius: 50;");

        return symbol;
    }

    private static Label createHeading(String text) {

        Label label = new Label(text);

        label.setStyle(
                "-fx-font-size: 28px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + INK + ";");

        return label;
    }

    private static Label createSubtitle(String text) {

        Label label = new Label(text);

        label.setStyle(
                "-fx-font-size: 13px;"
                + "-fx-text-fill: " + MUTED + ";");

        return label;
    }

    private static void configureButton(Button button) {

        button.setMinSize(150, 44);

        button.getStyleClass().addAll(
                "menu-button",
                "primary-button");
    }
    private static <T> Optional<T> showWithBackdrop(
            Dialog<T> dialog, Window owner) {
 LargeText.inherit(owner, dialog.getDialogPane());
 ReducedMotion.inherit(owner, dialog.getDialogPane());
        if (owner == null
                || owner.getScene() == null
                || !(owner.getScene().getRoot() instanceof Pane pane)) {

            return dialog.showAndWait();
        }

        Rectangle shade = new Rectangle();

        shade.setManaged(false);
        shade.setMouseTransparent(true);

        shade.setFill(
                Color.rgb(51, 26, 48, 0.30));

        shade.widthProperty().bind(
                pane.widthProperty());

        shade.heightProperty().bind(
                pane.heightProperty());

        pane.getChildren().add(shade);
        shade.toFront();

        try {

            return dialog.showAndWait();

        } finally {

            pane.getChildren().remove(shade);

            shade.widthProperty().unbind();
            shade.heightProperty().unbind();
        }
    }
}
