package View;

import java.util.EnumMap;
import java.util.Map;

import Model.ChallengeType;
import Model.GameDifficulty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Challenge Mode screen: a responsive grid with one card per challenge. Each
 * card has its own illustration, a short description, goal and turn-limit
 * chips, a difficulty choice and a Start button. The full rules are in the
 * card's tooltip so the cards stay easy to compare.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengeSelectionView {

    private final StackPane root = new StackPane();
    private final TextField nameField = new TextField();
    private final Label errorLabel = new Label();
    private final Button backButton = Theme.secondary("Back to Main Menu");
    private final Map<ChallengeType, Button> startButtons =
            new EnumMap<>(ChallengeType.class);
    private final Map<ChallengeType, ComboBox<String>> difficultyBoxes =
            new EnumMap<>(ChallengeType.class);

    public ChallengeSelectionView() {
        backButton.setId("challenge-back-button");
        backButton.setPrefHeight(40);
        backButton.setMinWidth(170);

        Label eyebrow = Theme.label("CHOOSE YOUR GOAL", "pg-eyebrow");
        Label title = Theme.label("Challenge Mode", "pg-title");
        Label subtitle = Theme.label(
                "A normal game of Ludo with one extra goal. Seven challenges, "
                        + "tracked automatically from real game events.",
                "pg-body");
        subtitle.setWrapText(true);
        subtitle.setMinHeight(Region.USE_PREF_SIZE);
        VBox heading = new VBox(4, eyebrow, title, subtitle);
        HBox.setHgrow(heading, Priority.ALWAYS);

        Label nameLabel = Theme.label("YOUR NAME", "pg-eyebrow");
        nameField.setPromptText("Enter your name");
        nameField.setText("Challenger");
        nameField.setPrefWidth(220);
        nameField.setAccessibleText("Challenger name");
        nameField.getStyleClass().add("pg-field");
        VBox nameBox = new VBox(4, nameLabel, nameField);
        nameBox.setAlignment(Pos.BOTTOM_LEFT);

        HBox header = new HBox(20, heading, nameBox);
        header.setAlignment(Pos.BOTTOM_LEFT);

        errorLabel.setStyle("-fx-text-fill: #C0334F; -fx-font-size: 12px;"
                + " -fx-font-weight: bold;");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);

        FlowPane cards = new FlowPane(18, 18);
        cards.setAlignment(Pos.TOP_CENTER);
        cards.setRowValignment(javafx.geometry.VPos.TOP);
        for (ChallengeType type : ChallengeType.values()) {
            cards.getChildren().add(createCard(type));
        }

        HBox top = new HBox(12, backButton);
        VBox content = new VBox(16, top, header, errorLabel, cards);
        content.setMaxWidth(1100);
        content.setPadding(new Insets(24, 32, 30, 32));

        StackPane holder = new StackPane(content);
        holder.setAlignment(Pos.TOP_CENTER);
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");

        root.getChildren().add(scroll);
        root.getStyleClass().addAll("menu-root", "pg-bg");
        root.setStyle("-fx-background-color: linear-gradient(from 0% 0% to 100% 100%,"
                + " #FFF0F7 0%, #F7EEFB 52%, #FFF7EC 100%);");
    }

    private VBox createCard(ChallengeType type) {
        ChallengeLook look = ChallengeLook.of(type);
        Node badge = look.badgeNode(56);

        Label name = Theme.label(type.getTitle(), "pg-heading");
        name.setWrapText(true);
        name.setMinHeight(Region.USE_PREF_SIZE);
        HBox nameRow = new HBox(12, badge, name);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(name, Priority.ALWAYS);

        Label description = Theme.label(type.getDescription(), "pg-body");
        description.setWrapText(true);
        description.setMinHeight(Region.USE_PREF_SIZE);

        FlowPane chips = new FlowPane(6, 6,
                Theme.chip(type.getShortGoal(), "pg-chip-pink"),
                Theme.chip(type.getLimitLabel(), "pg-chip-lilac"));

        Label difficultyLabel = Theme.label("DIFFICULTY", "pg-eyebrow");
        ComboBox<String> box = new ComboBox<>();
        for (GameDifficulty difficulty : type.getDifficulties()) {
            box.getItems().add(display(difficulty));
        }
        box.setValue(display(type.getDefaultDifficulty()));
        box.setPrefWidth(130);
        box.getStyleClass().add("pg-combo");
        box.setAccessibleText(type.getTitle() + " difficulty");
        difficultyBoxes.put(type, box);

        Button start = Theme.primary("Start Challenge");
        start.setId("start-" + type.name().toLowerCase().replace('_', '-'));
        start.setMaxWidth(Double.MAX_VALUE);
        start.setPrefHeight(44);
        startButtons.put(type, start);

        HBox pickRow = new HBox(10, box);
        pickRow.setAlignment(Pos.CENTER_LEFT);
        if (type.getDifficulties().size() < GameDifficulty.values().length) {
            pickRow.getChildren().add(
                    Theme.chip("Medium & Hard only", "pg-chip-cream"));
        }
        VBox difficultyRow = new VBox(4, difficultyLabel, pickRow);

        Region spring = new Region();
        VBox.setVgrow(spring, Priority.ALWAYS);
        VBox card = new VBox(12, nameRow, description, chips, spring,
                difficultyRow, start);
        card.setPadding(new Insets(20));
        card.setPrefWidth(330);
        card.setMinWidth(280);
        card.setMaxWidth(380);
        card.setMinHeight(312);
        card.setPrefHeight(312);
        card.getStyleClass().add("pg-card");
        card.setStyle("-fx-border-width: 1.2;");
        Tooltip.install(card, new Tooltip(rulesText(type)));
        card.hoverProperty().addListener((o, was, hovered) ->
                card.setTranslateY(hovered ? -3 : 0));
        return card;
    }

    private static String rulesText(ChallengeType type) {
        StringBuilder text = new StringBuilder(type.getTitle()).append("\n");
        for (String rule : type.getRules()) {
            text.append("\n\u2022 ").append(rule);
        }
        return text.toString();
    }

    private static String display(GameDifficulty difficulty) {
        String name = difficulty.name();
        return name.charAt(0) + name.substring(1).toLowerCase();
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
