package View;

import java.util.EnumMap;
import java.util.Map;

import Model.ChallengeType;
import Model.GameDifficulty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Challenge Mode screen: one attractive card per challenge, each with its
 * rules, a difficulty choice and a Start button.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengeSelectionView {

    private static final String PLUM = "#512B45";
    private static final String ROSE = "#A66C87";

    private final StackPane root = new StackPane();
    private final TextField nameField = new TextField();
    private final Label errorLabel = new Label();
    private final Button backButton = new Button("Back to Main Menu");
    private final Map<ChallengeType, Button> startButtons =
            new EnumMap<>(ChallengeType.class);
    private final Map<ChallengeType, ComboBox<String>> difficultyBoxes =
            new EnumMap<>(ChallengeType.class);

    public ChallengeSelectionView() {
        Label eyebrow = label("CHOOSE YOUR GOAL", 12, ROSE, true);
        Label title = label("Challenge Mode", 36, PLUM, true);
        Label subtitle = label(
                "Play a normal game of Ludo with one extra goal. "
                + "Progress is tracked automatically from real game events.",
                14, "#806B79", false);
        subtitle.setWrapText(true);
        subtitle.setMaxWidth(620);
        subtitle.setAlignment(Pos.CENTER);
        subtitle.setStyle(subtitle.getStyle() + " -fx-text-alignment: center;");

        Label nameLabel = label("Your name", 12, ROSE, true);
        nameField.setPromptText("Enter your name");
        nameField.setText("Challenger");
        nameField.setMaxWidth(260);
        nameField.setAccessibleText("Challenger name");
        nameField.setStyle("-fx-background-radius: 12; -fx-border-radius: 12;"
                + " -fx-border-color: #E7C5D5; -fx-background-color: white;"
                + " -fx-padding: 8 12; -fx-font-size: 14px;");
        VBox nameBox = new VBox(4, nameLabel, nameField);
        nameBox.setAlignment(Pos.CENTER);

        errorLabel.setStyle("-fx-text-fill: #C0334F; -fx-font-size: 12px;"
                + " -fx-font-weight: bold;");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);

        HBox cards = new HBox(22);
        cards.setAlignment(Pos.CENTER);
        for (ChallengeType type : ChallengeType.values()) {
            VBox card = createCard(type);
            HBox.setHgrow(card, Priority.ALWAYS);
            cards.getChildren().add(card);
        }

        backButton.setStyle(secondaryStyle());
        backButton.setMinWidth(180);
        backButton.setPrefHeight(42);
        backButton.setId("challenge-back-button");

        VBox content = new VBox(14, eyebrow, title, subtitle, nameBox,
                errorLabel, cards, backButton);
        content.setAlignment(Pos.CENTER);
        content.setMaxWidth(900);
        content.setPadding(new Insets(26, 30, 26, 30));

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: transparent;"
                + " -fx-background-color: transparent;");
        StackPane.setAlignment(content, Pos.TOP_CENTER);

        root.getChildren().add(scroll);
        root.getStyleClass().add("menu-root");
        root.setStyle("-fx-background-color: #FDF3F8;");
    }

    private VBox createCard(ChallengeType type) {
        Label badge = new Label(type == ChallengeType.CAPTURE ? "\u25CE" : "?");
        badge.setMinSize(54, 54);
        badge.setMaxSize(54, 54);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-radius: 27; -fx-font-size: 26px;"
                + " -fx-font-weight: bold; -fx-text-fill: " + PLUM + ";"
                + " -fx-background-color: " + (type == ChallengeType.CAPTURE
                        ? "#FBC1D7" : "#FCE6A8") + ";");

        Label name = label(type.getTitle(), 20, PLUM, true);
        name.setWrapText(true);
        Label goal = label(type.getDescription(), 14, "#8A3F65", true);
        goal.setWrapText(true);

        VBox rules = new VBox(6);
        for (String rule : rulesFor(type)) {
            Label line = label("\u2022  " + rule, 12, "#806B79", false);
            line.setWrapText(true);
            rules.getChildren().add(line);
        }

        Label difficultyLabel = label("Difficulty", 11, ROSE, true);
        ComboBox<String> box = new ComboBox<>();
        for (GameDifficulty difficulty : type.getDifficulties()) {
            box.getItems().add(display(difficulty));
        }
        box.setValue(display(type.getDefaultDifficulty()));
        box.setPrefWidth(150);
        box.setAccessibleText(type.getTitle() + " difficulty");
        difficultyBoxes.put(type, box);

        Button start = new Button("Start Challenge");
        start.setId("start-" + type.name().toLowerCase().replace('_', '-'));
        start.setMaxWidth(Double.MAX_VALUE);
        start.setPrefHeight(46);
        start.setStyle(primaryStyle());
        startButtons.put(type, start);

        VBox card = new VBox(10, badge, name, goal, rules, spacer(),
                difficultyLabel, box, start);
        card.setAlignment(Pos.TOP_LEFT);
        card.setPadding(new Insets(22));
        card.setMinWidth(300);
        card.setPrefWidth(400);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 22;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 22;"
                + " -fx-effect: dropshadow(gaussian, rgba(101,50,76,0.12),"
                + " 22, 0.12, 0, 6);");
        return card;
    }

    private static String[] rulesFor(ChallengeType type) {
        return switch (type) {
            case CAPTURE -> new String[] {
                "You play Red and go first against the Rival.",
                "A turn counts when you finish it, extra rolls included.",
                "A capture on your last allowed turn still counts.",
                "Normal Ludo rules: you need a 6 to leave the castle."};
            case QUIZ_MASTER -> new String[] {
                "Land on question squares to get questions from the "
                        + "question bank.",
                "Only your answers count; wrong answers do not end it.",
                "You fail only if the match ends first.",
                "Needs Medium or Hard: Easy has no question squares."};
        };
    }

    private static Region spacer() {
        Region region = new Region();
        VBox.setVgrow(region, Priority.ALWAYS);
        return region;
    }

    private static String display(GameDifficulty difficulty) {
        String name = difficulty.name();
        return name.charAt(0) + name.substring(1).toLowerCase();
    }

    private static Label label(String text, int size, String color,
            boolean bold) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-size: "
                + size + "px;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    static String primaryStyle() {
        return "-fx-background-color: linear-gradient(to bottom, #FBC1D7,"
                + " #E995B7); -fx-border-color: #C96491; -fx-border-width: 1.5;"
                + " -fx-border-radius: 14; -fx-background-radius: 14;"
                + " -fx-text-fill: #4E2340; -fx-font-weight: bold;"
                + " -fx-font-size: 14px; -fx-cursor: hand;";
    }

    static String secondaryStyle() {
        return "-fx-background-color: white; -fx-border-color: #E7C5D5;"
                + " -fx-border-width: 1.3; -fx-border-radius: 12;"
                + " -fx-background-radius: 12; -fx-text-fill: #5E334A;"
                + " -fx-font-weight: bold; -fx-font-size: 14px;"
                + " -fx-cursor: hand;";
    }

    // ------------------------------------------------------------ access

    public Parent getRoot() {
        return root;
    }

    public TextField getNameField() {
        return nameField;
    }

    public Button getBackButton() {
        return backButton;
    }

    public Button getStartButton(ChallengeType type) {
        return startButtons.get(type);
    }

    public GameDifficulty getSelectedDifficulty(ChallengeType type) {
        String shown = difficultyBoxes.get(type).getValue();
        return GameDifficulty.valueOf(shown.toUpperCase());
    }

    public ComboBox<String> getDifficultyBox(ChallengeType type) {
        return difficultyBoxes.get(type);
    }

    public void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setManaged(true);
        errorLabel.setVisible(true);
    }

    public void clearError() {
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
    }
}
