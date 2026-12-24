package View;

import Model.Challenge;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;

/**
 * Progress card shown beside the board during a challenge. It shows the
 * goal, a progress bar and the live progress text, and offers Restart
 * Challenge. It only observes the {@link Challenge}; it never changes it.
 *
 * MVC Component: View. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengePanelView {

    private final VBox root;
    private final Label statusLabel = new Label();
    private final Label progressLabel = new Label();
    private final ProgressBar progressBar = new ProgressBar(0);
    private final Button restartButton = new Button("Restart Challenge");

    public ChallengePanelView(Challenge challenge) {
        Label eyebrow = new Label("CHALLENGE");
        eyebrow.setStyle("-fx-text-fill: #A66C87; -fx-font-size: 11px;"
                + " -fx-font-weight: bold;");
        Label title = new Label(challenge.getType().getTitle());
        title.setWrapText(true);
        title.setStyle("-fx-text-fill: #512B45; -fx-font-size: 15px;"
                + " -fx-font-weight: bold;");
        Label objective = new Label(challenge.getObjective());
        objective.setWrapText(true);
        objective.setStyle("-fx-text-fill: #806B79; -fx-font-size: 12px;");

        progressBar.setMaxWidth(Double.MAX_VALUE);
        progressBar.setPrefHeight(14);
        progressBar.setId("challenge-progress-bar");
        progressLabel.setId("challenge-progress-text");
        progressLabel.setWrapText(true);
        progressLabel.setStyle("-fx-text-fill: #512B45; -fx-font-size: 13px;"
                + " -fx-font-weight: bold;");
        statusLabel.setId("challenge-status");

        restartButton.setId("restart-challenge-button");
        restartButton.setMaxWidth(Double.MAX_VALUE);
        restartButton.setStyle(ChallengeSelectionView.secondaryStyle()
                .replace("14px", "12px"));

        root = new VBox(8, eyebrow, title, objective, progressBar,
                progressLabel, statusLabel, restartButton);
        root.setAlignment(Pos.TOP_LEFT);
        root.setPadding(new Insets(12));
        root.setStyle("-fx-background-color: #FFF6FA; -fx-background-radius: 16;"
                + " -fx-border-color: #F1D6E2; -fx-border-radius: 16;");

        challenge.addChangeListener(() -> refresh(challenge));
        refresh(challenge);
    }

    /** Brings the card up to date with the challenge. */
    private void refresh(Challenge challenge) {
        progressBar.setProgress(Math.max(0.02, challenge.getProgress()));
        progressLabel.setText(challenge.getProgressText());
        String color = switch (challenge.getStatus()) {
            case IN_PROGRESS -> "#8A3F65";
            case SUCCEEDED -> "#1E8E5A";
            case FAILED -> "#C0334F";
        };
        progressBar.setStyle("-fx-accent: " + (challenge.isSuccess()
                ? "#49B77C" : challenge.isFinished() ? "#E85561" : "#E995B7")
                + ";");
        statusLabel.setText(switch (challenge.getStatus()) {
            case IN_PROGRESS -> "In progress";
            case SUCCEEDED -> "Completed";
            case FAILED -> "Failed";
        });
        statusLabel.setStyle("-fx-text-fill: " + color
                + "; -fx-font-size: 12px; -fx-font-weight: bold;");
    }

    public Parent getRoot() {
        return root;
    }

    public Button getRestartButton() {
        return restartButton;
    }
}
