package View;

import Model.AnimationSpeed;
import Model.GameSettings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The Settings screen: sound effects on or off with a volume slider, the
 * animation speed, and Reset to Defaults. Every control changes a real
 * preference that is saved automatically.
 *
 * MVC Component: View. Assignment 7 - Bonus 3 (Game Settings).
 */
public class SettingsView {

    private final StackPane root = new StackPane();
    private final CheckBox soundCheckBox = new CheckBox("Play sound effects");
    private final Slider volumeSlider = new Slider(
            GameSettings.MIN_VOLUME, GameSettings.MAX_VOLUME,
            GameSettings.DEFAULT_VOLUME);
    private final Label volumeValue = new Label();
    private final Button testSoundButton = new Button("Test sound");
    private final ToggleGroup speedGroup = new ToggleGroup();
    private final ToggleButton normalButton = new ToggleButton("Normal");
    private final ToggleButton fastButton = new ToggleButton("Fast");
    private final Button resetButton = new Button("Reset to Defaults");
    private final Button backButton = new Button("Back to Main Menu");
    private final Label statusLabel = new Label();

    public SettingsView() {
        Label eyebrow = text("PREFERENCES", 12, "#A66C87", true);
        Label title = text("Settings", 34, "#512B45", true);
        Label hint = text("Changes are saved automatically and kept the "
                + "next time you open the game.", 13, "#806B79", false);
        hint.setWrapText(true);

        soundCheckBox.setId("sound-enabled-checkbox");
        soundCheckBox.setStyle("-fx-text-fill: #512B45; -fx-font-size: 14px;"
                + " -fx-font-weight: bold;");
        volumeSlider.setId("volume-slider");
        volumeSlider.setBlockIncrement(5);
        volumeSlider.setMajorTickUnit(25);
        volumeSlider.setMinorTickCount(4);
        volumeSlider.setShowTickMarks(true);
        volumeSlider.setAccessibleText("Sound effects volume");
        HBox.setHgrow(volumeSlider, Priority.ALWAYS);
        volumeValue.setId("volume-value");
        volumeValue.setMinWidth(46);
        volumeValue.setStyle("-fx-text-fill: #8A3F65; -fx-font-size: 14px;"
                + " -fx-font-weight: bold;");
        testSoundButton.setId("test-sound-button");
        testSoundButton.setStyle(ChallengeSelectionView.secondaryStyle()
                .replace("14px", "12px"));
        HBox volumeRow = new HBox(12, text("Volume", 13, "#806B79", true),
                volumeSlider, volumeValue, testSoundButton);
        volumeRow.setAlignment(Pos.CENTER_LEFT);
        VBox soundSection = section("Sound effects",
                "Dice, moves, captures, questions and surprises.",
                soundCheckBox, volumeRow);

        normalButton.setToggleGroup(speedGroup);
        fastButton.setToggleGroup(speedGroup);
        normalButton.setId("speed-normal");
        fastButton.setId("speed-fast");
        normalButton.setUserData(AnimationSpeed.NORMAL);
        fastButton.setUserData(AnimationSpeed.FAST);
        for (ToggleButton button : new ToggleButton[] {normalButton, fastButton}) {
            button.setMinWidth(130);
            button.setPrefHeight(40);
            button.setStyle(speedStyle(false));
            button.selectedProperty().addListener((observable, was, is) ->
                    button.setStyle(speedStyle(is)));
        }
        // One choice must always stay selected.
        speedGroup.selectedToggleProperty().addListener(
                (observable, previous, selected) -> {
                    if (selected == null && previous != null) {
                        previous.setSelected(true);
                    }
                });
        HBox speedRow = new HBox(8, normalButton, fastButton);
        speedRow.setAlignment(Pos.CENTER_LEFT);
        VBox animationSection = section("Animation speed",
                "How fast the dice, pieces and cards animate. "
                        + "Fast is twice as quick.", speedRow);

        statusLabel.setId("settings-status");
        statusLabel.setStyle("-fx-text-fill: #1E8E5A; -fx-font-size: 12px;"
                + " -fx-font-weight: bold;");

        resetButton.setId("reset-settings-button");
        resetButton.setPrefHeight(44);
        resetButton.setStyle(ChallengeSelectionView.secondaryStyle());
        backButton.setId("settings-back-button");
        backButton.setPrefHeight(44);
        backButton.setMinWidth(180);
        backButton.setStyle(ChallengeSelectionView.primaryStyle());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(12, statusLabel, spacer, resetButton, backButton);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(16, eyebrow, title, hint, soundSection,
                animationSection, footer);
        card.setPadding(new Insets(30, 36, 28, 36));
        card.setMaxWidth(680);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 26;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 26;"
                + " -fx-effect: dropshadow(gaussian, rgba(101,50,76,0.12),"
                + " 26, 0.14, 0, 8);");

        StackPane holder = new StackPane(card);
        holder.setPadding(new Insets(26));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: transparent;"
                + " -fx-background-color: transparent;");
        root.getChildren().add(scroll);
        root.getStyleClass().add("menu-root");
        root.setStyle("-fx-background-color: #FDF3F8;");
    }

    private static VBox section(String name, String description,
            javafx.scene.Node... content) {
        Label heading = text(name, 17, "#512B45", true);
        Label sub = text(description, 12, "#806B79", false);
        sub.setWrapText(true);
        VBox box = new VBox(10);
        box.getChildren().addAll(heading, sub);
        box.getChildren().addAll(content);
        box.setPadding(new Insets(16));
        box.setStyle("-fx-background-color: #FFF9FB; -fx-background-radius: 18;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 18;");
        return box;
    }

    private static Label text(String value, int size, String color,
            boolean bold) {
        Label label = new Label(value);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-size: " + size
                + "px;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private static String speedStyle(boolean selected) {
        return selected
                ? "-fx-background-color: linear-gradient(to bottom, #FBC1D7,"
                        + " #E995B7); -fx-border-color: #C96491;"
                        + " -fx-border-radius: 12; -fx-background-radius: 12;"
                        + " -fx-text-fill: #4E2340; -fx-font-weight: bold;"
                        + " -fx-cursor: hand;"
                : "-fx-background-color: white; -fx-border-color: #E7C5D5;"
                        + " -fx-border-radius: 12; -fx-background-radius: 12;"
                        + " -fx-text-fill: #5E334A; -fx-font-weight: bold;"
                        + " -fx-cursor: hand;";
    }

    // ----------------------------------------------------------- display

    /** Shows the given settings in the controls. */
    public void showSettings(GameSettings settings) {
        soundCheckBox.setSelected(settings.soundEnabled());
        volumeSlider.setValue(settings.volume());
        volumeValue.setText(settings.volume() + "%");
        volumeSlider.setDisable(!settings.soundEnabled());
        volumeValue.setOpacity(settings.soundEnabled() ? 1.0 : 0.5);
        (settings.animationSpeed() == AnimationSpeed.FAST
                ? fastButton : normalButton).setSelected(true);
    }

    public void setStatus(String message, boolean error) {
        statusLabel.setText(message);
        statusLabel.setStyle("-fx-text-fill: " + (error ? "#C0334F" : "#1E8E5A")
                + "; -fx-font-size: 12px; -fx-font-weight: bold;");
    }

    public Parent getRoot() {
        return root;
    }

    public CheckBox getSoundCheckBox() {
        return soundCheckBox;
    }

    public Slider getVolumeSlider() {
        return volumeSlider;
    }

    public Label getVolumeValueLabel() {
        return volumeValue;
    }

    public Button getTestSoundButton() {
        return testSoundButton;
    }

    public ToggleButton getNormalSpeedButton() {
        return normalButton;
    }

    public ToggleButton getFastSpeedButton() {
        return fastButton;
    }

    public Button getResetButton() {
        return resetButton;
    }

    public Button getBackButton() {
        return backButton;
    }
}
