package View;

import java.time.Duration;

import Model.Challenge;
import Model.GameDifficulty;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Interpolator;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Success or failure card shown when a challenge ends: a clear verdict, the
 * challenge illustration, what happened, difficulty and time played, and the
 * Restart Challenge and Back to Main Menu actions.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengeResultView {

    private final StackPane root = new StackPane();
    private final Button restartButton = Theme.primary("Restart Challenge");
    private final Button menuButton = Theme.secondary("Back to Main Menu");

    public ChallengeResultView(Challenge challenge,
            GameDifficulty difficulty, Duration playTime) {
        boolean success = challenge.isSuccess();
        String accent = success ? "#3FAE7C" : "#D9566B";
        ChallengeLook look = ChallengeLook.of(challenge.getType());

        Label eyebrow = new Label(success
                ? "CHALLENGE COMPLETE" : "CHALLENGE FAILED");
        eyebrow.setId("challenge-result-heading");
        eyebrow.setStyle("-fx-text-fill: " + accent + "; -fx-font-size: 13px;"
                + " -fx-font-weight: bold;");

        Node verdict = verdictBadge(success, accent);
        Node illustration = look.badgeNode(44);

        Label title = Theme.label(challenge.getType().getTitle(), "pg-title");
        title.setStyle("-fx-font-size: 28px;");
        title.setWrapText(true);
        title.setMinHeight(Region.USE_PREF_SIZE);
        title.setAlignment(Pos.CENTER);
        title.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        HBox titleRow = new HBox(12, illustration, title);
        titleRow.setAlignment(Pos.CENTER);

        Label outcome = centered(challenge.getOutcomeMessage(), 17, "#8A3F65", true);
        outcome.setId("challenge-result-message");
        Label summary = centered(challenge.getSummary(), 14, "#7A6272", false);
        summary.setId("challenge-result-summary");

        FlowPane chips = new FlowPane(8, 8,
                Theme.chip("Difficulty: " + display(difficulty), "pg-chip-lilac"),
                Theme.chip("Time played: " + format(playTime), "pg-chip-cream"));
        chips.setAlignment(Pos.CENTER);

        restartButton.setId("challenge-restart-button");
        restartButton.setMinWidth(190);
        restartButton.setPrefHeight(46);
        menuButton.setId("challenge-menu-button");
        menuButton.setMinWidth(190);
        menuButton.setPrefHeight(46);
        HBox buttons = new HBox(12, restartButton, menuButton);
        buttons.setAlignment(Pos.CENTER);

        VBox card = new VBox(13, eyebrow, verdict, titleRow, outcome, summary,
                chips, buttons);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(32, 40, 32, 40));
        card.setMaxSize(600, VBox.USE_PREF_SIZE);
        card.getStyleClass().add("pg-card");
        card.setFillWidth(true);

        root.getChildren().add(card);
        root.setPadding(new Insets(26));
        root.getStyleClass().addAll("menu-root", "pg-bg");
        root.setStyle("-fx-background-color: linear-gradient(from 0% 0% to 100% 100%,"
                + " #FFF0F7 0%, #F7EEFB 52%, #FFF7EC 100%);");
        animateIn(card, verdict);
    }

    /** A round badge with a drawn tick (success) or cross (failure). */
    private static Node verdictBadge(boolean success, String accent) {
        Circle halo = new Circle(46, Color.web(accent, 0.16));
        Circle disc = new Circle(35, Color.web(accent));
        Polyline mark = success
                ? new Polyline(-13, 1, -4, 10, 14, -10)
                : new Polyline();
        if (!success) {
            mark = new Polyline(-11, -11, 11, 11);
        }
        mark.setStroke(Color.WHITE);
        mark.setStrokeWidth(7);
        mark.setStrokeLineCap(StrokeLineCap.ROUND);
        mark.setStrokeLineJoin(StrokeLineJoin.ROUND);
        StackPane stack = new StackPane(halo, disc, mark);
        if (!success) {
            Polyline other = new Polyline(11, -11, -11, 11);
            other.setStroke(Color.WHITE);
            other.setStrokeWidth(7);
            other.setStrokeLineCap(StrokeLineCap.ROUND);
            stack.getChildren().add(other);
        }
        stack.setMaxSize(92, 92);
        stack.setMinSize(92, 92);
        return stack;
    }

    private void animateIn(Node card, Node verdict) {
        FadeTransition fade = new FadeTransition(Motion.ms(300), card);
        fade.setFromValue(0);
        fade.setToValue(1);
        ScaleTransition pop = new ScaleTransition(Motion.ms(520), verdict);
        pop.setFromX(0.3);
        pop.setFromY(0.3);
        pop.setToX(1);
        pop.setToY(1);
        pop.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.3, 1.0));
        ReducedMotion.playDecorative(card, fade);
        ReducedMotion.playDecorative(verdict, pop);
    }

    private static Label centered(String text, int size, String colour,
            boolean bold) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.setAlignment(Pos.CENTER);
        label.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-text-fill: " + colour + "; -fx-font-size: " + size
                + "px;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private static String display(GameDifficulty difficulty) {
        String name = difficulty.name();
        return name.charAt(0) + name.substring(1).toLowerCase();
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
