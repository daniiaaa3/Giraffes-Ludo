package View;

import Model.AnimationSpeed;
import Model.AccessibilitySettings;
import Model.GameSettings;
import Model.GameTheme;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.ColumnConstraints;
import Model.TurnTimerOption;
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
    private final Button testSoundButton = Theme.secondary("Test sound");
    private final ToggleGroup speedGroup = new ToggleGroup();
    private final ToggleButton normalButton = new ToggleButton("Normal");
    private final ToggleButton fastButton = new ToggleButton("Fast");
    private final ToggleGroup timerGroup = new ToggleGroup();
    private final java.util.Map<TurnTimerOption, ToggleButton> timerButtons =
            new java.util.EnumMap<>(TurnTimerOption.class);
    private final Button resetButton = Theme.secondary("Reset to Defaults");
    private final Button backButton = Theme.primary("Back to Main Menu");
    private final Label statusLabel = new Label();

    private final CheckBox playerSymbols = accessibilityCheck(
            "accessibility-player-symbols", "Player symbols");

    private final CheckBox highContrast = accessibilityCheck(
            "accessibility-high-contrast", "High contrast");

    private final CheckBox largeText = accessibilityCheck(
            "accessibility-large-text", "Large text");

    private final CheckBox keyboardNavigation = accessibilityCheck(
            "accessibility-keyboard-navigation", "Keyboard navigation");

    private final CheckBox reducedMotion = accessibilityCheck(
            "accessibility-reduced-motion", "Reduced motion");

    private final java.util.Map<GameTheme, ThemePreviewCard>
            themeCards = new java.util.EnumMap<>(GameTheme.class);

    public SettingsView() {
        Label eyebrow = text("PREFERENCES", 12, "#A66C87", true);
        Label title = text("Settings", 30, "#512B45", true);
        Label hint = text("Changes are saved automatically and kept the "
                + "next time you open the game.", 13, "#806B79", false);
        hint.setWrapText(true);

        soundCheckBox.setId("sound-enabled-checkbox");
        soundCheckBox.getStyleClass().add("pg-check");
        volumeSlider.setId("volume-slider");
        volumeSlider.getStyleClass().add("pg-slider");
        volumeSlider.setBlockIncrement(5);
        volumeSlider.setMajorTickUnit(25);
        volumeSlider.setMinorTickCount(4);
        volumeSlider.setShowTickMarks(false);
        volumeSlider.setAccessibleText("Sound effects volume");
        HBox.setHgrow(volumeSlider, Priority.ALWAYS);
        volumeValue.setId("volume-value");
        volumeValue.setMinWidth(46);
        volumeValue.setStyle(
                "-fx-text-fill: -gt-value;"
                + "-fx-font-size: 14px;"
                + "-fx-font-weight: bold;");
        testSoundButton.setId("test-sound-button");
        testSoundButton.setStyle("-fx-font-size: 12px;");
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
            button.getStyleClass().add("pg-seg");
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

        HBox timerRow = new HBox(8);
        timerRow.setAlignment(Pos.CENTER_LEFT);
        for (TurnTimerOption option : TurnTimerOption.values()) {
            ToggleButton button = new ToggleButton(
                    option.isOn() ? option.getSeconds() + " s" : "Off");
            button.setToggleGroup(timerGroup);
            button.setId("turn-timer-" + (option.isOn()
                    ? Integer.toString(option.getSeconds()) : "off"));
            button.setUserData(option);
            button.setMinWidth(76);
            button.setPrefHeight(40);
            button.getStyleClass().add("pg-seg");
            timerButtons.put(option, button);
            timerRow.getChildren().add(button);
        }
        // One choice must always stay selected.
        timerGroup.selectedToggleProperty().addListener(
                (observable, previous, selected) -> {
                    if (selected == null && previous != null) {
                        previous.setSelected(true);
                    }
                });
        VBox timerSection = section("Turn timer",
                "The time limit new games start with. A turn that runs out "
                        + "ends automatically; you can still change it for "
                        + "each game in Player Setup.", timerRow);

        GridPane themeGrid = new GridPane();

        themeGrid.setHgap(12);
        themeGrid.setVgap(12);

        for (int column = 0; column < 2; column++) {

            ColumnConstraints constraints =
                    new ColumnConstraints();

            constraints.setPercentWidth(50);
            constraints.setHgrow(Priority.ALWAYS);

            themeGrid.getColumnConstraints().add(constraints);
        }

        int index = 0;

        for (GameTheme theme : GameTheme.values()) {

            ThemePreviewCard themeCard =
                    new ThemePreviewCard(theme);

            themeCards.put(theme, themeCard);

            themeGrid.add(themeCard, index % 2, index / 2);

            index++;
        }

        VBox appearanceSection = section(
                "Appearance",
                "Choose your game theme.",
                themeGrid);

        VBox accessibilitySection = section(
                "Accessibility",
                "Choose the options that make the game easier to use.",
                accessibilityRow(playerSymbols,
                        "Identify players using distinct symbols."),
                accessibilityRow(highContrast,
                        "Improve contrast between text and backgrounds."),
                accessibilityRow(largeText,
                        "Increase interface text size."),
                accessibilityRow(keyboardNavigation,
                        "Roll dice and select pieces using the keyboard."),
                accessibilityRow(reducedMotion,
                        "Reduce non-essential visual animations."));

        accessibilitySection.setId("accessibility-section");

        statusLabel.setId("settings-status");
        statusLabel.setStyle("-fx-text-fill: #1E8E5A; -fx-font-size: 12px;"
                + " -fx-font-weight: bold;");

        resetButton.setId("reset-settings-button");
        resetButton.setPrefHeight(44);
        backButton.setId("settings-back-button");
        backButton.setPrefHeight(44);
        backButton.setMinWidth(180);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(12, statusLabel, spacer, resetButton, backButton);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(12, eyebrow, title, hint,
                appearanceSection, accessibilitySection, soundSection,
                animationSection, timerSection, footer);
        card.setPadding(new Insets(22, 34, 22, 34));
        card.setMaxWidth(680);
        card.getStyleClass().add("pg-card");

        StackPane holder = new StackPane(card);
        holder.setPadding(new Insets(16, 26, 16, 26));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.getChildren().add(scroll);
        root.getStyleClass().addAll(
                "menu-root", "pg-bg", "theme-settings");
        root.setStyle("-fx-background-color: linear-gradient(from 0% 0% to 100% 100%,"
                + " #FFF0F7 0%, #F7EEFB 52%, #FFF7EC 100%);");
    }

    private static CheckBox accessibilityCheck(
            String id, String title) {

        CheckBox check = new CheckBox(title);
        check.setId(id);
        check.getStyleClass().add("pg-check");
        check.setWrapText(true);
        check.setAccessibleText(title);
        return check;
    }

    private static VBox accessibilityRow(
            CheckBox check, String description) {

        Label hint = Theme.label(description, "pg-caption");
        hint.setWrapText(true);
        hint.setPadding(new Insets(0, 0, 0, 25));

        check.setAccessibleHelp(description);

        return new VBox(4, check, hint);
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
        box.getStyleClass().add("pg-card-soft");
        return box;
    }

    private static Label text(String value, int size, String color,
            boolean bold) {

        Label label = new Label(value);

        String themeColor = switch (color) {
            case "#A66C87" -> "-gt-eyebrow";
            case "#806B79" -> "-gt-muted";
            default -> "-gt-heading";
        };

        label.setStyle(
                "-fx-text-fill: " + themeColor + ";"
                + "-fx-font-size: " + size + "px;"
                + (bold ? "-fx-font-weight: bold;" : ""));

        return label;
    }

    // ----------------------------------------------------------- display

    /** Shows the given settings in the controls. */
    public void showSettings(GameSettings settings) {
        AccessibilitySettings accessibility = settings.accessibility();

        playerSymbols.setSelected(accessibility.playerSymbols());
        highContrast.setSelected(accessibility.highContrast());
        largeText.setSelected(accessibility.largeText());
        keyboardNavigation.setSelected(accessibility.keyboardNavigation());
        reducedMotion.setSelected(accessibility.reducedMotion());

        soundCheckBox.setSelected(settings.soundEnabled());
        volumeSlider.setValue(settings.volume());
        volumeValue.setText(settings.volume() + "%");
        volumeSlider.setDisable(!settings.soundEnabled());
        volumeValue.setOpacity(settings.soundEnabled() ? 1.0 : 0.5);
        (settings.animationSpeed() == AnimationSpeed.FAST
                ? fastButton : normalButton).setSelected(true);
        timerButtons.get(settings.turnTimer()).setSelected(true);

        for (GameTheme theme : GameTheme.values()) {

            themeCards.get(theme).setThemeSelected(
                    theme == settings.theme());
        }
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

    public ToggleButton getTurnTimerButton(TurnTimerOption option) {
        return timerButtons.get(option);
    }

    public ThemePreviewCard getThemeButton(GameTheme theme) {
        return themeCards.get(theme);
    }

    public java.util.List<CheckBox> getAccessibilityControls() {
        return java.util.List.of(
                playerSymbols, highContrast, largeText,
                keyboardNavigation, reducedMotion);
    }

    public AccessibilitySettings getSelectedAccessibility() {
        return new AccessibilitySettings(
                playerSymbols.isSelected(),
                highContrast.isSelected(),
                largeText.isSelected(),
                keyboardNavigation.isSelected(),
                reducedMotion.isSelected());
    }

    public Button getResetButton() {
        return resetButton;
    }

    public Button getBackButton() {
        return backButton;
    }
}
