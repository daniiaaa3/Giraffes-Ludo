package View;

import Model.GameTheme;
import Model.Question;
import Model.StudyPlanner;
import Model.StudyPracticeSession;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.IntConsumer;

import static View.StudyLook.*;

/** Untimed study session with immediate feedback, scheduled dates and a recap. */
public final class StudyPracticeView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private final BorderPane root;

    public StudyPracticeView(GameTheme theme) {
        root = StudyLook.root(theme);
    }

    public Parent getRoot() {
        return root;
    }

    public void showQuestion(StudyPracticeSession session, IntConsumer answer, Runnable exit) {
        render(session, null, null, "", answer, () -> {}, exit);
    }

    public void showFeedback(StudyPracticeSession session, StudyPracticeSession.Answer result,
                             StudyPlanner.Card updated, String saveWarning, Runnable next, Runnable exit) {
        render(session, result, updated, saveWarning, ignored -> {}, next, exit);
    }

    private void render(StudyPracticeSession session, StudyPracticeSession.Answer result,
                        StudyPlanner.Card updated, String saveWarning, IntConsumer answer,
                        Runnable next, Runnable exit) {
        StudyPlanner.Card card = session.current().orElseThrow();
        Question question = card.question();
        header(root, session.mode().title(), session.player() + "  ·  Untimed practice",
                button("study-exit-practice", "Back to study planner", false, exit));

        Label position = label("Question " + (session.answered() + (result == null ? 1 : 0))
                + " of " + session.size(), 14, MUTED, true);
        HBox top = new HBox(8, position, spring(), badge(card.status()));
        top.setAlignment(Pos.CENTER_LEFT);
        VBox content = panel(top, bar(session.answered() / (double) session.size(), ACCENT),
                note(card.reason()), label(question.getText(), 24, INK, true));
        for (int display = 0; display < session.answerOrder().size(); display++) {
            int original = session.answerOrder().get(display);
            String letter = String.valueOf((char) ('A' + display));
            Button choice = button("study-answer-" + original, letter + "    " + question.getAnswers().get(original),
                    false, () -> answer.accept(original));
            choice.setAlignment(Pos.CENTER_LEFT);
            choice.setMinHeight(48);
            choice.setAccessibleText(question.getAnswers().get(original));
            if (result != null) {
                boolean isCorrect = question.isCorrect(original);
                boolean selected = result.result().getSelectedAnswerIndex() == original;
                choice.setDisable(true);
                choice.setStyle(choice.getStyle() + "-fx-opacity:1;");
                if (isCorrect || selected) {
                    choice.setText((isCorrect ? "✓    " : "✗    ") + question.getAnswers().get(original));
                    choice.setStyle(choice.getStyle() + "-fx-text-fill:" + (isCorrect ? GREEN : RED)
                            + ";-fx-background-color:" + (isCorrect ? "-edu-eaf6ee" : "-edu-fdecf0") + ";");
                }
            }
            content.getChildren().add(choice);
        }
        if (result != null) {
            content.getChildren().add(feedback(result, updated, saveWarning));
            Button advance = button("study-next-question",
                    session.remaining() == 0 ? "View session results" : "Next question", true, next);
            content.getChildren().add(advance);
        }
        place(content);
    }

    private VBox feedback(StudyPracticeSession.Answer answer, StudyPlanner.Card updated, String warning) {
        boolean correct = answer.result().isCorrect();
        Question question = answer.card().question();
        Label main = label(correct ? "Great job! That’s correct."
                : "Not quite. Let’s review this again.", 17, correct ? GREEN : RED, true);
        VBox content = new VBox(6, main);
        if (!correct) {
            content.getChildren().add(note("Correct answer: " + question.getAnswers().get(question.getCorrectAnswerIndex())));
        }
        if (updated != null) {
            String text = updated.status() == StudyPlanner.Status.MISSED
                    ? "This question is available for extra review."
                    : "Next review: " + DATE.format(updated.nextReview()) + " · "
                    + updated.intervalDays() + " day interval";
            Label scheduled = label(text, 13, correct ? GREEN : MUTED, true);
            scheduled.setId("study-feedback-date");
            content.getChildren().add(scheduled);
        }
        content.getChildren().add(note("Source: " + question.getSource()));
        if (!warning.isBlank()) {
            Label status = label(warning, 13, RED, true);
            status.setId("study-save-warning");
            content.getChildren().add(status);
        }
        content.setPadding(new Insets(12));
        content.setStyle("-fx-background-radius:11;-fx-background-color:"
                + (correct ? "-edu-eaf6ee" : "-edu-fdecf0") + ";");
        return content;
    }

    public void showSummary(StudyPracticeSession session, StudyPlanner.Plan latest,
                            int unsaved, Runnable back) {
        header(root, "Study session results", session.player(),
                button("study-summary-back", "Study planner", false, back));
        int total = session.answered();
        int correct = session.correct();
        Label score = label(correct + " / " + total, 34, GREEN, true);
        Label saved = note(unsaved == 0 ? "All session answers were saved."
                : unsaved + " answer(s) could not be saved. The score includes them, but the saved plan may not.");
        VBox result = panel(title("Nice work with Gigi!"), score,
                bar(total == 0 ? 0 : correct / (double) total, GREEN),
                note("Correct answers in this session"), saved);
        if (latest != null) {
            result.getChildren().add(label("Daily progress: " + latest.practicedToday()
                    + " / " + latest.settings().dailyGoal(), 16, ACCENT, true));
            result.getChildren().add(note(latest.due() + " questions currently due for review."));
        } else {
            result.getChildren().add(note("The latest saved study plan could not be loaded."));
        }
        VBox details = panel(title("Questions studied"));
        for (StudyPracticeSession.Answer answer : session.results()) {
            Question question = answer.card().question();
            Label state = label(answer.result().isCorrect() ? "Correct" : "Incorrect", 13,
                    answer.result().isCorrect() ? GREEN : RED, true);
            Label title = label(question.getText(), 14, INK, true);
            VBox detail = new VBox(4, title, state);
            if (!answer.result().isCorrect()) {
                detail.getChildren().add(note("Correct answer: "
                        + question.getAnswers().get(question.getCorrectAnswerIndex())));
            }
            detail.setPadding(new Insets(8, 0, 8, 0));
            details.getChildren().add(detail);
        }
        VBox body = new VBox(12, result, details,
                button("study-return-plan", "Return to study planner", true, back));
        body.setMaxWidth(880);
        VBox holder = new VBox(body);
        holder.setAlignment(Pos.TOP_CENTER);
        holder.setPadding(new Insets(4));
        scroll(root, holder);
    }

    private void place(VBox content) {
        content.setMaxWidth(880);
        VBox holder = new VBox(content);
        holder.setAlignment(Pos.TOP_CENTER);
        holder.setPadding(new Insets(4));
        VBox.setVgrow(content, Priority.NEVER);
        scroll(root, holder);
    }
}
