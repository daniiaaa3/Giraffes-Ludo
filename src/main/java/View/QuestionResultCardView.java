
package View;

import java.util.Objects;

import Model.QuestionResultEvent;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Animated feedback card for educational questions.
 *
 * MVC Component: View
 * Iteration: 3
 */
public final class QuestionResultCardView extends VBox {

	private final Label symbol;
	private final PopupTheme colors;
    private final Label title;
    private final Label movement;
    private final Label feedbackDetails;
    private final Label sourceLabel;
    public QuestionResultCardView() {
        this(PopupTheme.classic());
    }

    public QuestionResultCardView(PopupTheme colors) {
        this.colors = colors;

        setId("question-result-card");

        setAlignment(Pos.CENTER);

        setSpacing(10);

        setPadding(new Insets(18));

        setPrefWidth(510);
        setMaxWidth(510);

        Label brand = createLabel(
                "GIRAFFES LUDO | QUESTION RESULT",
                10);

        symbol = createLabel("", 34);

        symbol.setMinSize(58, 58);
        symbol.setMaxSize(58, 58);

        title = createLabel("", 23);

        title.setId("question-result-title");

        movement = createLabel("", 30);

        movement.setId("question-result-movement");

        feedbackDetails = createLabel("", 14);

        feedbackDetails.setId(
                "question-result-feedback");

        feedbackDetails.setWrapText(true);
        feedbackDetails.setMaxWidth(455);

        sourceLabel = createLabel("", 11);

        sourceLabel.setId("question-result-source");

        sourceLabel.setWrapText(true);
        sourceLabel.setMaxWidth(455);

        getChildren().addAll(
                brand,
                symbol,
                title,
                movement,
                feedbackDetails,
                sourceLabel);

        setVisible(false);
        setManaged(false);
    }

    /**
     * Receives feedback from the existing Observer.
     */
    public void setFeedbackMessage(String message) {

        feedbackDetails.setText(message);
    }

    /**
     * Displays the actual question result.
     * No game state is changed by this view.
     */
    public void showResult(
            QuestionResultEvent result) {

        Objects.requireNonNull(result);

        boolean correct = result.isCorrect();

        String accent = colors.semanticAccent(
                correct ? "#36876A" : "#A14B63");

        String background = colors.semanticBackground(
                correct ? "#E7F7EF" : "#FCE9EF");

        setStyle(
                "-fx-background-color: "
                + background + ";"
                + "-fx-background-radius: 20;"
                + "-fx-border-color: "
                + accent + ";"
                + "-fx-border-width: 1.5;"
                + "-fx-border-radius: 20;");

        setEffect(new DropShadow(
                12,
                Color.web(accent, 0.20)));

        symbol.setText(correct ? "✓" : "✕");

        symbol.setTextFill(Color.web(accent));

        symbol.setStyle(
                "-fx-font-size: 34px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + accent + ";"
                + "-fx-background-color: " + colors.surface("#FFFFFF") + ";"
                + "-fx-background-radius: 50;"
                + "-fx-border-color: " + accent + ";"
                + "-fx-border-radius: 50;");

        title.setText(correct
                ? "Correct Answer!"
                : "Not Quite!");

        title.setStyle(
                "-fx-font-size: 23px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + accent + ";");

        int steps = result.getMovementSteps();

        String signedSteps = steps > 0
                ? "+" + steps
                : String.valueOf(steps);

        movement.setText(
                signedSteps
                + (Math.abs(steps) == 1
                    ? " STEP"
                    : " STEPS"));

        movement.setStyle(
                "-fx-font-size: 30px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + accent + ";");

        if (!correct) {

            String correctAnswer =
                    result.getQuestion()
                            .getAnswers()
                            .get(result.getQuestion()
                                    .getCorrectAnswerIndex());

            feedbackDetails.setText(
                    feedbackDetails.getText()
                    + "\nCorrect answer: "
                    + correctAnswer);
        }

        sourceLabel.setText(
                "Source: "
                + result.getQuestion().getSource());

        setAccessibleText(
                title.getText()
                + ", "
                + movement.getText());

        setManaged(true);
        setVisible(true);

        playReveal();
    }

    /**
     * Reveals the result with a soft pop animation.
     */
    private void playReveal() {
        if (ReducedMotion.isEnabled(this)) {

            setOpacity(1);
            setScaleX(1);
            setScaleY(1);

            return;
        }

        setOpacity(0);

        setScaleX(0.90);
        setScaleY(0.90);

        FadeTransition fade =
                new FadeTransition(
                        Motion.ms(350), this);

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale =
                new ScaleTransition(
                        Motion.ms(350), this);

        scale.setToX(1);
        scale.setToY(1);

        new ParallelTransition(
                fade, scale).play();
    }

    private Label createLabel(
            String text, int size) {

        Label label = new Label(text);

        label.setAlignment(Pos.CENTER);

        label.setStyle(
                "-fx-font-family: 'Nunito';"
                + "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-alignment: center;"
                + "-fx-text-fill: " + colors.text("#592A42") + ";");

        return label;
    }
}
