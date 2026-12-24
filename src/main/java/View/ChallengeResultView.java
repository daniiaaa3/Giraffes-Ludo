package View;

import java.time.Duration;

import Model.Challenge;
import Model.GameDifficulty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The success or failure card shown when a challenge ends, with
 * Restart Challenge and Back to Main Menu.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengeResultView {

    private final StackPane root = new StackPane();
    private final Button restartButton = new Button("Restart Challenge");
    private final Button menuButton = new Button("Back to Main Menu");

    public ChallengeResultView(Challenge challenge,
            GameDifficulty difficulty, Duration playTime) {
        boolean success = challenge.isSuccess();
        String accent = success ? "#49B77C" : "#E85561";

        Label eyebrow = new Label(success
                ? "CHALLENGE COMPLETE" : "CHALLENGE FAILED");
        eyebrow.setId("challenge-result-heading");
        eyebrow.setStyle("-fx-text-fill: " + accent + "; -fx-font-size: 13px;"
                + " -fx-font-weight: bold;");

        Label badge = new Label(success ? "\u2713" : "\u2717");
        badge.setMinSize(72, 72);
        badge.setMaxSize(72, 72);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-radius: 36; -fx-font-size: 38px;"
                + " -fx-font-weight: bold; -fx-text-fill: white;"
                + " -fx-background-color: " + accent + ";");

        Label title = new Label(challenge.getType().getTitle());
        title.setWrapText(true);
        title.setStyle("-fx-text-fill: #512B45; -fx-font-size: 28px;"
                + " -fx-font-weight: bold;");
        Label outcome = new Label(challenge.getOutcomeMessage());
        outcome.setId("challenge-result-message");
        outcome.setWrapText(true);
        outcome.setStyle("-fx-text-fill: #8A3F65; -fx-font-size: 16px;"
                + " -fx-font-weight: bold;");
        Label summary = new Label(challenge.getSummary());
        summary.setId("challenge-result-summary");
        summary.setWrapText(true);
        summary.setStyle("-fx-text-fill: #806B79; -fx-font-size: 14px;");
        Label details = new Label("Difficulty: " + difficulty.name().charAt(0)
                + difficulty.name().substring(1).toLowerCase()
                + "     Time played: " + format(playTime));
        details.setStyle("-fx-text-fill: #A66C87; -fx-font-size: 12px;");

        restartButton.setId("challenge-restart-button");
        restartButton.setMinWidth(190);
        restartButton.setPrefHeight(46);
        restartButton.setStyle(ChallengeSelectionView.primaryStyle());
        menuButton.setId("challenge-menu-button");
        menuButton.setMinWidth(190);
        menuButton.setPrefHeight(46);
        menuButton.setStyle(ChallengeSelectionView.secondaryStyle());

        javafx.scene.layout.HBox buttons =
                new javafx.scene.layout.HBox(12, restartButton, menuButton);
        buttons.setAlignment(Pos.CENTER);

        VBox card = new VBox(12, eyebrow, badge, title, outcome, summary,
                details, buttons);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(34, 40, 34, 40));
        card.setMaxSize(560, VBox.USE_PREF_SIZE);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 26;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 26;"
                + " -fx-effect: dropshadow(gaussian, rgba(101,50,76,0.14),"
                + " 26, 0.14, 0, 8);");
        card.setFillWidth(true);

        root.getChildren().add(card);
        root.setPadding(new Insets(26));
        root.getStyleClass().add("menu-root");
        root.setStyle("-fx-background-color: #FDF3F8;");
    }

    private static String format(Duration duration) {
        long seconds = Math.max(0, duration.getSeconds());
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    public Parent getRoot() {
        return root;
    }

    public Button getRestartButton() {
        return restartButton;
    }

    public Button getMenuButton() {
        return menuButton;
    }
}
