package View;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * Light, centered main menu matching Giraffes Ludo's other screens.
 * No navigation or gameplay behavior is changed.
 */
public class MainMenuView {

    private final StackPane root;
    private final Button newGameButton;
    private final Button continueButton;
    private final Button challengeButton;
    private final Button settingsButton;
    private final Button historyButton;
    private final Button questionsButton;

    public MainMenuView() {
        // Left panel: keep the full introduction and all actions visually centered.
        Label eyebrow = centeredLabel("GIRAFFES GROUP PRESENTS", 12, "#A66C87", true);
        Label title = centeredLabel("GIRAFFES LUDO", 39, "#512B45", true);
        Label tagline = centeredLabel("Roll the dice. Learn as you play.", 21, "#A05277", true);
        Label description = centeredLabel(
                "Race your friends, answer quiz challenges,\nand be the first to reach home.",
                14, "#806B79", false);
        description.setWrapText(true);
        description.setMaxWidth(390);
        description.setLineSpacing(4);

        HBox features = new HBox(8,
                feature("2–4 PLAYERS"), feature("3 LEVELS"), feature("QUIZ CHALLENGES"));
        features.setAlignment(Pos.CENTER);

        newGameButton = createButton("New Game", true);
        continueButton = createButton("Continue Game", false);
        continueButton.setId("continue-game-button");
        setContinueAvailable(false, null);
        challengeButton = createButton("Challenge Mode", false);
        challengeButton.setId("challenge-mode-button");
        historyButton = createButton("Game History", false);
        questionsButton = createButton("Question Management", false);
        // Two buttons per row keep the whole menu inside the smallest window.
        HBox challengeRow = pair(challengeButton, historyButton);
        settingsButton = createButton("Settings", false);
        settingsButton.setId("settings-button");
        HBox managementRow = pair(questionsButton, settingsButton);
        VBox actions = new VBox(10, newGameButton, continueButton,
                challengeRow, managementRow);
        actions.setAlignment(Pos.CENTER);
        actions.setFillWidth(true);
        actions.setMaxWidth(375);

        VBox left = new VBox(14, eyebrow, title, tagline, description, features, actions);
        left.setAlignment(Pos.CENTER);
        left.setPadding(new Insets(34, 35, 34, 35));
        left.setPrefWidth(520);
        left.setMinWidth(480);
        left.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 26 0 0 26;");

        // Restore the preview heading and color legend, keeping the centered board and no dice.
        Label previewLabel = centeredLabel("READY FOR YOUR NEXT MATCH?", 12, "#A66C87", true);
        Label previewTitle = centeredLabel("Choose your colors", 23, "#512B45", true);

        LudoBoardPreview preview = new LudoBoardPreview();
        preview.setMinWidth(0);
        preview.setMaxWidth(310);

        Label caption = centeredLabel("Pick your players and let the fun begin.", 13, "#897482", false);
        HBox legend = new HBox(12,
                legend("#49B77C", "GREEN"),
                legend("#F0C541", "YELLOW"),
                legend("#E85561", "RED"),
                legend("#4A90E2", "BLUE"));
        legend.setAlignment(Pos.CENTER);

        VBox previewContent = new VBox(13, previewLabel, previewTitle, preview, caption, legend);
        previewContent.setAlignment(Pos.CENTER);
        previewContent.setFillWidth(false);
        previewContent.setMaxWidth(345);

        // Keep the preview centered independently of the left-side menu.
        StackPane right = new StackPane(previewContent);
        right.setAlignment(Pos.CENTER);
        right.setPadding(new Insets(20));
        right.setPrefWidth(390);
        right.setMinWidth(355);
        right.setStyle("-fx-background-color: #FFF9FB; -fx-background-radius: 0 26 26 0;");

        HBox menu = new HBox(0, left, right);
        menu.setAlignment(Pos.CENTER);
        menu.setMaxSize(910, 620);
        menu.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 26;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 26;"
                + " -fx-effect: dropshadow(gaussian, rgba(101,50,76,0.12), 26, 0.14, 0, 8);");

        root = new StackPane(menu);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(26));
        root.getStyleClass().add("menu-root");
        root.setStyle("-fx-background-color: #FDF3F8;");
        animateEntrance(menu);
    }

    /** Places secondary buttons side by side with equal widths. */
    private HBox pair(Button... buttons) {
        HBox row = new HBox(10, buttons);
        row.setAlignment(Pos.CENTER);
        for (Button button : buttons) {
            HBox.setHgrow(button, javafx.scene.layout.Priority.ALWAYS);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setPrefHeight(46);
        }
        return row;
    }

    private Label centeredLabel(String text, int fontSize, String color, boolean bold) {
        Label label = new Label(text);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setAlignment(Pos.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-size: " + fontSize
                + "px;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private Label feature(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #92536F; -fx-font-size: 10px; -fx-font-weight: bold;"
                + " -fx-padding: 8 11; -fx-background-color: #FCEAF1;"
                + " -fx-background-radius: 20; -fx-border-color: #F3D6E2;"
                + " -fx-border-radius: 20;");
        return label;
    }

    private HBox legend(String color, String name) {
        Label dot = new Label("●");
        dot.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 15px;");
        Label text = new Label(name);
        text.setStyle("-fx-text-fill: #876F7E; -fx-font-size: 10px; -fx-font-weight: bold;");
        HBox item = new HBox(4, dot, text);
        item.setAlignment(Pos.CENTER);
        return item;
    }

    private Button createButton(String text, boolean primary) {
        Button button = new Button(text);
        button.setPrefHeight(primary ? 56 : 46);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER);

        // Moderately rounded corners (not pill-shaped) with a refined hover state.
        final String normal = buttonStyle(primary, false);
        final String hovered = buttonStyle(primary, true);
        button.setStyle(normal);
        button.setOnMouseEntered(e -> {
            button.setStyle(hovered);
            hover(button, 1.018);
        });
        button.setOnMouseExited(e -> {
            button.setStyle(normal);
            hover(button, 1.0);
        });
        return button;
    }

    private String buttonStyle(boolean primary, boolean hovered) {
        if (primary) {
            return "-fx-background-color: linear-gradient(to bottom, "
                    + (hovered ? "#FFD1E2, #EB91B5" : "#FBC1D7, #E995B7") + ");"
                    + " -fx-border-color: #C96491; -fx-border-width: 1.5;"
                    + " -fx-border-radius: 14; -fx-background-radius: 14;"
                    + " -fx-text-fill: #4E2340; -fx-font-weight: bold; -fx-font-size: 15px;"
                    + " -fx-effect: dropshadow(gaussian, rgba(177,67,115,0.27), 14, 0.16, 0, 5);"
                    + " -fx-cursor: hand;";
        }
        return "-fx-background-color: " + (hovered ? "#FFF0F6" : "#FFFFFF") + ";"
                + " -fx-border-color: " + (hovered ? "#DDA1BB" : "#E7C5D5") + ";"
                + " -fx-border-width: 1.3; -fx-border-radius: 12; -fx-background-radius: 12;"
                + " -fx-text-fill: #5E334A; -fx-font-weight: bold; -fx-font-size: 14px;"
                + " -fx-effect: dropshadow(gaussian, rgba(133,68,97,0.11), 10, 0.10, 0, 3);"
                + " -fx-cursor: hand;";
    }

    private void hover(Button button, double scale) {
        ScaleTransition transition = new ScaleTransition(Duration.millis(145), button);
        transition.setToX(scale);
        transition.setToY(scale);
        transition.play();
    }

    private void animateEntrance(HBox menu) {
        FadeTransition fade = new FadeTransition(Duration.millis(370), menu);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(370), menu);
        slide.setFromY(10);
        slide.setToY(0);
        new ParallelTransition(fade, slide).play();
    }

    /**
     * Enables Continue Game only when a saved game exists.
     *
     * @param available true if a save file is present
     * @param summary short description shown as a tooltip, or null
     */
    public final void setContinueAvailable(boolean available, String summary) {
        continueButton.setDisable(!available);
        continueButton.setOpacity(available ? 1.0 : 0.55);
        continueButton.setTooltip(new Tooltip(available
                ? (summary == null ? "Resume your saved game" : summary)
                : "No saved game yet. Use Save Game during a match."));
    }

    public Parent getRoot() { return root; }
    public Button getNewGameButton() { return newGameButton; }
    public Button getContinueButton() { return continueButton; }
    public Button getChallengeButton() { return challengeButton; }
    public Button getSettingsButton() { return settingsButton; }
    public Button getHistoryButton() { return historyButton; }
    public Button getQuestionsButton() { return questionsButton; }
}
