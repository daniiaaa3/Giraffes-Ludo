package View;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.scene.control.ComboBox;

/**
 * Displays surprise event notifications.
 *
 * MVC Component: View
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public final class SurpriseDialog {

    private static final String INK = "#55354B";
    private static final String MUTED = "#8D7385";
    private static final String PINK = "#B3558E";
    private static final String BORDER = "#EBD8E3";
    private static final String PANEL = "#FFFAFD";

    private SurpriseDialog() {
    }

    public static void show(String message, Window owner) {

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Giraffes Ludo - Surprise");
        dialog.initModality(Modality.APPLICATION_MODAL);

        if (owner != null) {
            dialog.initOwner(owner);
        }

        DialogPane pane = dialog.getDialogPane();

        pane.setPrefWidth(440);

        pane.setStyle(
                "-fx-background-color: " + PANEL + ";"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-width: 1.3;"
                + "-fx-padding: 18;");

        Label eyebrow =
                new Label("✦ SPECIAL SQUARE EVENT");

        eyebrow.setStyle(
                "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + PINK + ";");

        Label symbol = new Label("🎁");

        symbol.setStyle(
                "-fx-font-size: 38px;"
                + "-fx-background-color: #F3DFED;"
                + "-fx-background-radius: 50;"
                + "-fx-padding: 14;");

        Label title = new Label("Surprise!");

        title.setStyle(
                "-fx-font-size: 28px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + INK + ";");

        Label subtitle =
                new Label("You've landed on a surprise square");

        subtitle.setStyle(
                "-fx-font-size: 13px;"
                + "-fx-text-fill: " + MUTED + ";");

        Label eventMessage = new Label(message);

        eventMessage.setWrapText(true);
        eventMessage.setAlignment(Pos.CENTER);
        eventMessage.setMaxWidth(370);

        eventMessage.setStyle(
                "-fx-font-size: 16px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-alignment: center;"
                + "-fx-text-fill: " + INK + ";");

        VBox messageCard = new VBox(eventMessage);

        messageCard.setAlignment(Pos.CENTER);
        messageCard.setPadding(new Insets(20));

        messageCard.setStyle(
                "-fx-background-color: #F8EDF4;"
                + "-fx-background-radius: 14;");

        Label footer = new Label("GIRAFFES LUDO");

        footer.setStyle(
                "-fx-font-size: 10px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + MUTED + ";");

        VBox content = new VBox(
                12,
                eyebrow,
                symbol,
                title,
                subtitle,
                messageCard,
                footer);

        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(16));

        pane.setContent(content);

        ButtonType continueType = new ButtonType(
                "Continue",
                ButtonBar.ButtonData.OK_DONE);

        pane.getButtonTypes().add(continueType);

        Button continueButton =
                (Button) pane.lookupButton(continueType);

        continueButton.setMinSize(140, 42);

        continueButton.setStyle(
                "-fx-background-color: " + PINK + ";"
                + "-fx-background-radius: 12;"
                + "-fx-text-fill: white;"
                + "-fx-font-size: 14px;"
                + "-fx-font-weight: bold;"
                + "-fx-cursor: hand;");

        dialog.showAndWait();
    }
    /**
     * Displays a mandatory selection for a surprise event.
     *
     * SRS Requirements: FR-3.6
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

        dialog.setTitle("Giraffes Ludo - Surprise");
        dialog.initModality(Modality.APPLICATION_MODAL);

        if (owner != null) {
            dialog.initOwner(owner);
        }

        DialogPane pane = dialog.getDialogPane();

        pane.setPrefWidth(440);

        pane.setStyle(
                "-fx-background-color: " + PANEL + ";"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-padding: 18;");

        Label eyebrow =
                new Label("✦ SURPRISE EVENT");

        eyebrow.setStyle(
                "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + PINK + ";");

        Label symbol = new Label("🎁");

        symbol.setStyle(
                "-fx-font-size: 38px;"
                + "-fx-background-color: #F3DFED;"
                + "-fx-background-radius: 50;"
                + "-fx-padding: 14;");

        Label heading = new Label(title);

        heading.setStyle(
                "-fx-font-size: 26px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + INK + ";");

        Label subtitle =
                new Label("Select an available option");

        subtitle.setStyle(
                "-fx-font-size: 13px;"
                + "-fx-text-fill: " + MUTED + ";");

        ComboBox<String> choice = new ComboBox<>();

        choice.getItems().addAll(options);
        choice.setPromptText("Choose an option");
        choice.setMaxWidth(Double.MAX_VALUE);
        choice.setMinHeight(46);

        choice.setStyle(
                "-fx-background-color: white;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-background-radius: 12;"
                + "-fx-border-radius: 12;"
                + "-fx-font-size: 14px;");

        VBox content = new VBox(
                16,
                eyebrow,
                symbol,
                heading,
                subtitle,
                choice);

        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(20));

        pane.setContent(content);

        ButtonType continueType = new ButtonType(
                "Continue",
                ButtonBar.ButtonData.OK_DONE);

        pane.getButtonTypes().add(continueType);

        Button continueButton =
                (Button) pane.lookupButton(continueType);

        continueButton.setMinSize(140, 42);

        continueButton.setStyle(
                "-fx-background-color: " + PINK + ";"
                + "-fx-background-radius: 12;"
                + "-fx-text-fill: white;"
                + "-fx-font-size: 14px;"
                + "-fx-font-weight: bold;"
                + "-fx-cursor: hand;");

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

        return dialog.showAndWait().orElseThrow(
                () -> new IllegalStateException(
                        "A valid selection is required."));
    }
}