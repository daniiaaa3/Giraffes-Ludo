package View;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import Model.GameState;
import Model.GameTheme;
import Model.MatchReview;
import Model.MatchReview.Frame;
import Model.MatchReview.Option;
import Model.MatchReview.Recording;
import Model.Piece;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Retry genuine decisions from completed matches. The learner may inspect
 * every legal alternative, but no practice move can change the original
 * recording, leaderboard, save slot or quiz accuracy.
 */
public final class MatchReviewPracticeView {
    private final Recording recording;
    private final List<Integer> exercises;
    private final Map<Integer, Boolean> firstAttempts = new LinkedHashMap<>();
    private final StackPane root;
    private MatchReviewView.ReplayBoard board;
    private final StackPane boardHolder = new StackPane();
    private final Label title = Theme.label("Strategy practice", "pg-title");
    private final Label counter = Theme.label("", "pg-caption");
    private final ProgressBar progress = new ProgressBar(0);
    private final Label boardTitle = Theme.label("", "pg-heading");
    private final Label prompt = SoloLook.wrap("", "pg-body");
    private final MatchReviewView.RecordedDice dice;
    private final GameTheme theme;
    private final VBox choices = new VBox(8);
    private final VBox feedback = new VBox(8);
    private final Label feedbackTitle = Theme.label("", "pg-heading");
    private final Label feedbackText = SoloLook.wrap("", "pg-body");
    private final VBox mascotAndFeedback;
    private final Button previous = Theme.secondary("Previous");
    private final Button reset = Theme.secondary("Try another choice");
    private final Button next = Theme.primary("Next decision");
    private final Button finish = Theme.secondary("Session summary");
    private final Button back = Theme.secondary("Back to replay");
    private final Label session = Theme.label("", "pg-caption");
    private final Label error = SoloLook.wrap("", "pg-body");
    private final VBox main;
    private final VBox summaryPane = new VBox(14);
    private int index;
    private boolean answered;
    private boolean invalid;

    public MatchReviewPracticeView(Recording recording, int initialFrame, Runnable onBack) {
        this(recording, initialFrame, onBack, GameTheme.CLASSIC_PASTEL);
    }

    public MatchReviewPracticeView(Recording recording, int initialFrame,
                                   Runnable onBack, GameTheme theme) {
        this.theme = Objects.requireNonNull(theme);
        this.dice = new MatchReviewView.RecordedDice(theme);
        this.recording = Objects.requireNonNull(recording);
        List<Integer> eligible = new ArrayList<>();
        for (int i = 0; i < recording.size(); i++) {
            Frame f = recording.at(i);
            // Whole-session practice uses human choices. A user may also
            // deliberately open a specific Gigi decision from the timeline.
            if (f.isReviewableDecision() && (!recording.summary().isComputer(f.actorSeat())
                    || i == initialFrame)) eligible.add(i);
        }
        exercises = List.copyOf(eligible);
        index = initialFrame >= 0 ? Math.max(0, exercises.indexOf(initialFrame)) : 0;
        back.setOnAction(e -> onBack.run());
        HBox header = new HBox(10, title, new Region(), back);
        HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setId("strategy-practice-progress");
        counter.setId("strategy-practice-counter");
        boardHolder.setPrefHeight(440);
        boardHolder.setMinHeight(330);
        VBox boardCard = SoloLook.card(10, boardTitle, boardHolder,
                SoloLook.wrap("Select a highlighted piece on the original recorded board.", "pg-caption"));
        boardCard.setMinWidth(360);
        HBox.setHgrow(boardCard, Priority.ALWAYS);
        choices.setFillWidth(true);
        feedback.getChildren().addAll(feedbackTitle, feedbackText);
        VBox.setVgrow(feedbackText, Priority.NEVER);
        HBox mascotFeedback = new HBox(10, SoloLook.mascot(65, 115, false), feedback);
        HBox.setHgrow(feedback, Priority.ALWAYS);
        mascotFeedback.setAlignment(Pos.CENTER_LEFT);
        mascotAndFeedback = new VBox(mascotFeedback);
        mascotAndFeedback.setPadding(new Insets(12));
        mascotAndFeedback.getStyleClass().add("pg-card-soft");
        error.setStyle("-fx-text-fill:#A23C55;");
        error.managedProperty().bind(error.visibleProperty());
        error.setVisible(false);
        VBox right = SoloLook.card(10, Theme.label("What would you play?", "pg-heading"),
                prompt, dice, choices, mascotAndFeedback, error);
        right.setPrefWidth(365);
        right.setMinWidth(305);
        HBox columns = new HBox(12, boardCard, right);
        columns.setAlignment(Pos.TOP_CENTER);

        previous.setId("strategy-previous");
        reset.setId("strategy-retry");
        next.setId("strategy-next");
        finish.setId("strategy-summary");
        previous.setOnAction(e -> {
            if (index > 0) { index--; showExercise(); }
        });
        reset.setOnAction(e -> showExercise());
        next.setOnAction(e -> {
            if (index + 1 < exercises.size()) { index++; showExercise(); }
            else showSummary();
        });
        finish.setOnAction(e -> showSummary());
        HBox buttons = new HBox(10, previous, reset, next, new Region(), finish);
        HBox.setHgrow(buttons.getChildren().get(3), Priority.ALWAYS);
        buttons.setAlignment(Pos.CENTER_LEFT);
        VBox controls = SoloLook.card(8, session, buttons);
        main = new VBox(12, counter, progress, columns, controls);
        summaryPane.setVisible(false);
        summaryPane.setManaged(false);
        root = SoloLook.screen(new VBox(12, header, main, summaryPane));
        if (exercises.isEmpty()) showSummary();
        else showExercise();
    }

    private Frame current() { return recording.at(exercises.get(index)); }

    /** Always reconstruct a fresh state; retries cannot inherit a past trial's move. */
    private void showExercise() {
        if (exercises.isEmpty()) { showSummary(); return; }
        main.setVisible(true);
        main.setManaged(true);
        summaryPane.setVisible(false);
        summaryPane.setManaged(false);
        answered = false;
        invalid = false;
        error.setVisible(false);
        Frame frame = current();
        counter.setText("Decision " + (index + 1) + " of " + exercises.size()
                + " · From recorded event " + (exercises.get(index) + 1));
        progress.setProgress((double) (index + 1) / exercises.size());
        boardTitle.setText(frame.actorName() + "'s recorded turn");
        prompt.setText("The real dice have already been rolled. Choose the piece you think is best.");
        dice.show(frame.dice(), recording.summary().board());
        feedbackTitle.setText("Think before you move");
        feedbackTitle.setStyle("");
        feedbackText.setText("Look for captures, protected squares and the route home.");
        choices.getChildren().clear();
        try {
            GameState state = MatchReview.openDecision(frame);
            board = new MatchReviewView.ReplayBoard(frame.position(), theme);
            board.setPrefHeight(440);
            boardHolder.getChildren().setAll(board);
            board.renderState(state, true, piece -> choose(piece.getId()));
            for (Option option : frame.decision().options()) {
                String text = option.pieceName() + (option.from() == Piece.CASTLE_PROGRESS
                        ? " · In castle" : " · Move from position " + option.from());
                Button choice = Theme.secondary(text);
                choice.setId("strategy-piece-" + option.pieceId());
                choice.setMaxWidth(Double.MAX_VALUE);
                choice.setOnAction(e -> choose(option.pieceId()));
                choices.getChildren().add(choice);
            }
        } catch (RuntimeException problem) {
            invalid = true;
            boardHolder.getChildren().clear();
            error.setText("The saved decision cannot be rebuilt with the current rules. Skip to another.");
            error.setVisible(true);
        }
        updateControls();
    }

    /** Execute the selected piece against a fresh copy of the real board and dice. */
    private void choose(int pieceId) {
        if (answered || invalid) return;
        try {
            MatchReview.Trial trial = MatchReview.tryMove(current(), pieceId);
            answered = true;
            firstAttempts.putIfAbsent(exercises.get(index), trial.matchesAdvisor());
            for (var child : choices.getChildren()) child.setDisable(true);
            board.render(trial.landing(), false, null);
            boardTitle.setText("Your alternative landing");
            feedbackTitle.setText(trial.matchesAdvisor() ? "Great strategic choice!" : "Let's compare your move");
            feedbackTitle.setStyle(trial.matchesAdvisor()
                    ? "-fx-text-fill:#287E5B;" : "-fx-text-fill:#A05277;");
            String actual = trial.selected().describe();
            String preferred = trial.advisor().pieceName() + ": " + trial.advisor().describe();
            int original = current().decision().selectedPiece();
            String text = "You chose " + trial.selected().pieceName() + ". " + actual
                    + ".\n\nOriginal match: Piece " + (original + 1)
                    + ".\nBalanced advisor: " + preferred + ".";
            if (trial.difference() > 0) {
                text += "\nAdvisor score difference: " + trial.difference()
                        + " (a heuristic, not a guaranteed better result).";
            }
            if (trial.selected().has(MatchReview.Fact.QUESTION)
                    || trial.selected().has(MatchReview.Fact.SURPRISE)) {
                text += "\nOnly the first landing is previewed; no new random question or surprise is triggered.";
            }
            feedbackText.setText(text);
        } catch (RuntimeException problem) {
            invalid = true;
            error.setText("This choice could not be simulated. The original recording was not modified.");
            error.setVisible(true);
        }
        updateControls();
    }

    private void updateControls() {
        int aligned = (int) firstAttempts.values().stream().filter(Boolean::booleanValue).count();
        session.setText("First attempts: " + firstAttempts.size() + " / " + exercises.size()
                + " · Advisor agreement: " + aligned + " / " + firstAttempts.size());
        previous.setDisable(index <= 0);
        reset.setDisable(!answered || invalid);
        next.setDisable(!answered && !invalid);
        next.setText(index == exercises.size() - 1 ? "Finish practice" : "Next decision");
    }

    private void showSummary() {
        main.setVisible(false);
        main.setManaged(false);
        summaryPane.setVisible(true);
        summaryPane.setManaged(true);
        summaryPane.getChildren().clear();
        int aligned = (int) firstAttempts.values().stream().filter(Boolean::booleanValue).count();
        Label summaryTitle = Theme.label(exercises.isEmpty() ? "No multi-piece decisions recorded"
                : "Strategy practice summary", "pg-title");
        String message = exercises.isEmpty()
                ? "Play another match to collect choices that can be reviewed."
                : "Your first attempts are counted once per decision. Retrying is for learning, not raising a score.";
        VBox intro = SoloLook.card(10, summaryTitle, SoloLook.wrap(message, "pg-body"));
        HBox cards = new HBox(12, metric("Attempted", firstAttempts.size() + " / " + exercises.size()),
                metric("Advisor agreement", firstAttempts.isEmpty() ? "—" : aligned + " / " + firstAttempts.size()),
                metric("Different choices", Integer.toString(firstAttempts.size() - aligned)));
        VBox review = new VBox(8, Theme.label("Decisions to revisit", "pg-heading"));
        List<Integer> different = firstAttempts.entrySet().stream().filter(e -> !e.getValue())
                .map(Map.Entry::getKey).toList();
        if (different.isEmpty()) {
            review.getChildren().add(SoloLook.wrap("No attempted decision needs another comparison.", "pg-body"));
        } else {
            for (int event : different) {
                Button item = Theme.secondary("Review event " + (event + 1) + " · " + recording.at(event).actorName());
                item.setMaxWidth(Double.MAX_VALUE);
                item.setOnAction(e -> {
                    index = exercises.indexOf(event);
                    showExercise();
                });
                review.getChildren().add(item);
            }
        }
        Button continuePractice = Theme.primary("Continue practicing");
        continuePractice.setDisable(exercises.isEmpty());
        continuePractice.setOnAction(e -> {
            // Continue first at an unanswered choice, otherwise restart
            // the first exercise without resetting the attempt metrics.
            index = 0;
            for (int i = 0; i < exercises.size(); i++) {
                if (!firstAttempts.containsKey(exercises.get(i))) { index = i; break; }
            }
            showExercise();
        });
        summaryPane.getChildren().addAll(intro, cards, SoloLook.card(8, review), continuePractice);
    }

    private VBox metric(String name, String value) {
        VBox box = SoloLook.card(5, Theme.label(name, "pg-caption"), Theme.label(value, "pg-title"));
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    public Parent getRoot() { return root; }
}
