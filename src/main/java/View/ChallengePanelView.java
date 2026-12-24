package View;

import java.util.ArrayList;
import java.util.List;

import Model.Challenge;
import Model.Challenge.ProgressLine;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Progress card shown beside the board during a challenge: the challenge
 * illustration, its goal, one progress bar per independent goal (two for
 * Combo Hero), the turns left and Restart Challenge. It only observes the
 * {@link Challenge}; it never changes it.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengePanelView {

    private final VBox root;
    private final Label statusLabel = new Label();
    private final Label progressLabel = new Label();
    private final ProgressBar firstBar = new ProgressBar(0);
    private final List<ProgressBar> bars = new ArrayList<>();
    private final List<Label> counts = new ArrayList<>();
    private final Button restartButton = Theme.secondary("Restart Challenge");

    public ChallengePanelView(Challenge challenge) {
        ChallengeLook look = ChallengeLook.of(challenge.getType());
        Label eyebrow = Theme.label("CHALLENGE", "pg-eyebrow");
        Label title = Theme.label(challenge.getType().getTitle(), "pg-heading");
        title.setStyle("-fx-font-size: 15px;");
        title.setWrapText(true);
        title.setMinHeight(Region.USE_PREF_SIZE);
        VBox titles = new VBox(1, eyebrow, title);
        HBox.setHgrow(titles, Priority.ALWAYS);
        statusLabel.setId("challenge-status");
        statusLabel.getStyleClass().add("pg-chip");
        HBox header = new HBox(10, look.badgeNode(40), titles);
        header.setAlignment(Pos.CENTER_LEFT);

        Label objective = Theme.label(challenge.getObjective(), "pg-body");
        objective.setStyle("-fx-font-size: 12px;");
        objective.setWrapText(true);
        objective.setMinHeight(Region.USE_PREF_SIZE);

        root = new VBox(9, header, objective);
        List<ProgressLine> lines = challenge.getProgressLines();
        for (int i = 0; i < lines.size(); i++) {
            ProgressBar bar = i == 0 ? firstBar : new ProgressBar(0);
            bar.getStyleClass().add("pg-progress");
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setPrefHeight(14);
            bars.add(bar);
            Label name = Theme.label("", "pg-caption");
            name.setStyle("-fx-font-weight: bold; -fx-text-fill: #5E334A;");
            name.setText(lines.size() > 1 || !isPercentLine(lines.get(i))
                    ? lines.get(i).label() : "Progress");
            Label count = Theme.label("", "pg-caption");
            count.setStyle("-fx-font-weight: bold; -fx-text-fill: #8A3F65;");
            count.setId("challenge-progress-count-" + i);
            counts.add(count);
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            HBox caption = new HBox(name, gap, count);
            root.getChildren().addAll(caption, bar);
        }
        firstBar.setId("challenge-progress-bar");

        progressLabel.setId("challenge-progress-text");
        progressLabel.setWrapText(true);
        progressLabel.setMinHeight(Region.USE_PREF_SIZE);
        progressLabel.setStyle("-fx-text-fill: #512B45; -fx-font-size: 11px;"
                + " -fx-font-weight: bold;");
        progressLabel.managedProperty().bind(progressLabel.visibleProperty());
        restartButton.setId("restart-challenge-button");
        restartButton.setMaxWidth(Double.MAX_VALUE);
        restartButton.setStyle("-fx-font-size: 12px;");
        statusLabel.setMinWidth(Region.USE_PREF_SIZE);
        javafx.scene.layout.FlowPane statusRow =
                new javafx.scene.layout.FlowPane(8, 4, statusLabel, progressLabel);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        root.getChildren().addAll(statusRow, restartButton);
        root.setAlignment(Pos.TOP_LEFT);
        root.setPadding(new Insets(14));
        root.getStyleClass().add("pg-card-soft");

        challenge.addChangeListener(() -> refresh(challenge, true));
        refresh(challenge, false);
    }

    /** Challenges with a single generic line show a percentage, not a count. */
    private static boolean isPercentLine(ProgressLine line) {
        return line.target() == 100;
    }

    /** Brings the card up to date with the challenge. */
    private void refresh(Challenge challenge, boolean animate) {
        List<ProgressLine> lines = challenge.getProgressLines();
        for (int i = 0; i < bars.size() && i < lines.size(); i++) {
            ProgressLine line = lines.get(i);
            ProgressBar bar = bars.get(i);
            double target = Math.max(0.02, line.fraction());
            if (animate) {
                new Timeline(new KeyFrame(Motion.ms(320),
                        new KeyValue(bar.progressProperty(), target))).play();
            } else {
                bar.setProgress(target);
            }
            bar.getStyleClass().remove("pg-progress-done");
            if (line.fraction() >= 1.0 || challenge.isSuccess()) {
                bar.getStyleClass().add("pg-progress-done");
            }
            counts.get(i).setText(isPercentLine(line)
                    ? Math.round(line.fraction() * 100) + "%"
                    : line.current() + " / " + line.target());
        }
        progressLabel.setText(challenge.getStatusText());
        progressLabel.setVisible(!challenge.getStatusText().isEmpty());
        statusLabel.getStyleClass().removeAll(
                "pg-chip-lilac", "pg-chip-mint", "pg-chip-pink");
        statusLabel.setText(switch (challenge.getStatus()) {
            case IN_PROGRESS -> "In progress";
            case SUCCEEDED -> "Completed";
            case FAILED -> "Failed";
        });
        statusLabel.getStyleClass().add(switch (challenge.getStatus()) {
            case IN_PROGRESS -> "pg-chip-lilac";
            case SUCCEEDED -> "pg-chip-mint";
            case FAILED -> "pg-chip-pink";
        });
        if (animate && challenge.isSuccess()) {
            Theme.scale(root, 1.03);
            javafx.animation.PauseTransition settle =
                    new javafx.animation.PauseTransition(Motion.ms(220));
            settle.setOnFinished(event -> Theme.scale(root, 1.0));
            settle.play();
        }
    }

    public Parent getRoot() {
        return root;
    }

    public Button getRestartButton() {
        return restartButton;
    }
}
