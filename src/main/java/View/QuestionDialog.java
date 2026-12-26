
package View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import Controller.QuestionController;
import Controller.QuestionFeedbackObserver;
import Model.Question;
import Model.QuestionDifficulty;
import Model.QuestionResultEvent;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Modality;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Compact, accessible question dialog for Educational Ludo.
 *
 * The QuestionController handles selection and answer submission.
 * The QuestionFeedbackObserver generates movement feedback.
 * GameplayController handles movement after this modal dialog returns.
 *
 * This view never changes the game state or advances a turn.
 */
public final class QuestionDialog {

	private static final String INK = "-popup-ink";
	private static final String MUTED = "-popup-muted";
	private static final String PINK = "-popup-primary";
	private static final String BORDER = "-popup-border";
	private static final String PANEL = "-popup-panel";

    private static final double OPTION_WIDTH = 510;
    private static final double CONTENT_WIDTH = 532;
    private static final double VIEWPORT_HEIGHT = 510;

    private final QuestionController questionController;

    public QuestionDialog(QuestionController questionController) {
        this.questionController = Objects.requireNonNull(
                questionController, "Question controller is required");
    }

    public Optional<QuestionResultEvent> showQuestion(
            QuestionDifficulty difficulty) {
        return showQuestion(difficulty, null);
    }

    /**
     * Opens a non-skippable modal question,
     * optionally owned by the game.
     */
    public Optional<QuestionResultEvent> showQuestion(
            QuestionDifficulty difficulty, Window owner) {

        Objects.requireNonNull(
                difficulty, "Question difficulty is required");

        Question question =
                questionController.startQuestion(difficulty);

        Rectangle backdrop = installBackdrop(owner);

        try {
            return createDialog(question, owner).showAndWait();
        } finally {
            if (questionController.hasActiveQuestion()) {
                questionController.cancelQuestion();
            }

            removeBackdrop(backdrop);
        }
    }

    private Dialog<QuestionResultEvent> createDialog(
            Question question, Window owner) {

        Dialog<QuestionResultEvent> dialog = new Dialog<>();
        PopupTheme colors = PopupTheme.from(owner);

        dialog.setTitle("Giraffes Ludo - Question");
        dialog.initStyle(StageStyle.TRANSPARENT);
        dialog.initModality(Modality.APPLICATION_MODAL);

        if (owner != null) {
            dialog.initOwner(owner);
        }

        DialogPane pane = dialog.getDialogPane();

        pane.setPrefWidth(620);
        pane.setMinWidth(620);

        pane.setStyle(
                "-popup-ink: " + colors.text("#55354B") + ";"
                + "-popup-muted: " + colors.muted("#8D7385") + ";"
                + "-popup-primary: " + colors.primary("#B3558E") + ";"
                + "-popup-border: " + colors.border("#EBD8E3") + ";"
                + "-popup-panel: " + colors.surface("#FFFAFD") + ";"
                + "-popup-surface: " + colors.surface("#FFFFFF") + ";"
                + "-popup-hover: " + colors.soft("#FFF1F8") + ";"
                + "-popup-action-text: " + colors.actionText("#FFFFFF") + ";"
                + "-popup-correct: " + colors.semanticBackground("#E6F5EC") + ";"
                + "-popup-wrong: " + colors.semanticBackground("#FFF0F3") + ";"
                + "-popup-correct-border: " + colors.semanticAccent("#4CA47A") + ";"
                + "-popup-wrong-border: " + colors.semanticAccent("#D8748C") + ";"
                + "-fx-background-color: " + PANEL + ";"
                + "-fx-background-radius: 22;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 22;"
                + "-fx-border-width: 1.3;"
                + "-fx-padding: 14 24 16 24;"
                + "-fx-effect: dropshadow(gaussian,"
                + " rgba(75,37,65,0.22), 22, 0.18, 0, 8);");

        ButtonType continueType = new ButtonType(
                "Continue", ButtonBar.ButtonData.OK_DONE);

        pane.getButtonTypes().add(continueType);

        Button continueButton =
                (Button) pane.lookupButton(continueType);

        continueButton.setDisable(true);
        continueButton.setMinSize(144, 42);
        continueButton.setStyle(primaryButtonStyle());

        QuestionCardView questionCard =
                new QuestionCardView(question, colors);

        Label chooseLabel =
                new Label("SELECT YOUR ANSWER");

        chooseLabel.setStyle(
                "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + MUTED + ";");

        VBox answers = new VBox(7);
        answers.setAlignment(Pos.TOP_LEFT);

        List<Button> answerButtons = new ArrayList<>();

        AtomicReference<QuestionResultEvent> submitted =
                new AtomicReference<>();

        QuestionResultCardView feedbackCard =
                new QuestionResultCardView(colors);

        /*
         * Observer Design Pattern:
         *
         * The concrete observer receives question results
         * from QuestionEngine through QuestionController.
         *
         * It generates the movement feedback message,
         * while this view remains responsible for display.
         */
        QuestionFeedbackObserver feedbackObserver =
                new QuestionFeedbackObserver(
                        feedbackCard::setFeedbackMessage);

        questionController.addObserver(feedbackObserver);

        /*
         * Unregister the observer when the dialog closes
         * to prevent retaining references to an old view.
         */
        dialog.setOnHidden(event ->
                questionController.removeObserver(
                        feedbackObserver));

        VBox content = new VBox(
                12,
                questionCard,
                chooseLabel,
                answers,
                feedbackCard);

        content.setPadding(new Insets(6, 8, 6, 8));
        content.setPrefWidth(CONTENT_WIDTH);
        content.setMinWidth(CONTENT_WIDTH);
        content.setFillWidth(false);
        content.setAlignment(Pos.TOP_LEFT);

        ScrollPane scroll = new ScrollPane(content);

        scroll.setFitToWidth(false);
        scroll.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER);

        scroll.setVbarPolicy(
                ScrollPane.ScrollBarPolicy.AS_NEEDED);

        scroll.setPrefViewportHeight(VIEWPORT_HEIGHT);
        scroll.setPrefHeight(VIEWPORT_HEIGHT + 2);
        scroll.setMinHeight(VIEWPORT_HEIGHT + 2);
        scroll.setMaxHeight(VIEWPORT_HEIGHT + 2);

        scroll.setStyle(
                "-fx-background-color: transparent;"
                + "-fx-background: transparent;"
                + "-fx-border-color: transparent;");

        pane.setContent(scroll);

        for (int i = 0;
                i < question.getAnswers().size();
                i++) {

            final int selectedIndex = i;

            String answer =
                    question.getAnswers().get(i);

            String letter = String.valueOf(
                    (char) ('A' + i));

            Button option = new Button(
                    letter + ".   " + answer);

            option.setAlignment(Pos.CENTER_LEFT);
            option.setWrapText(true);

            option.setPrefWidth(OPTION_WIDTH);
            option.setMinWidth(OPTION_WIDTH);
            option.setMaxWidth(OPTION_WIDTH);

            double optionHeight =
                    answer.length() > 95 ? 76
                    : answer.length() > 62 ? 62 : 50;

                    if (LargeText.isEnabledFor(owner)) {

                        option.setMinHeight(optionHeight);
                        option.setPrefHeight(
                                javafx.scene.layout.Region.USE_COMPUTED_SIZE);
                        option.setMaxHeight(Double.MAX_VALUE);

                    } else {

                        option.setPrefHeight(optionHeight);
                        option.setMinHeight(optionHeight);
                        option.setMaxHeight(optionHeight);
                    }

            option.setStyle(
                    answerStyle(
                            colors.surface("#FFFFFF"),
                            colors.border("#EBD8E3")));

            option.setOnMouseEntered(event -> {
                if (submitted.get() == null) {
                    option.setStyle(
                            answerStyle(
                                    colors.soft("#FFF1F8"),
                                    colors.primary("#B3558E")));
                }
            });

            option.setOnMouseExited(event -> {
                if (submitted.get() == null) {
                    option.setStyle(
                            answerStyle(
                                    colors.surface("#FFFFFF"),
                                    colors.border("#EBD8E3")));
                }
            });

            option.setOnAction(event -> {

                if (submitted.get() != null) {
                    return;
                }

                /*
                 * Submitting the answer publishes an event.
                 * The registered QuestionFeedbackObserver
                 * updates feedbackDetails synchronously.
                 */
                QuestionResultEvent result =
                        questionController.submitAnswer(
                                selectedIndex);

                submitted.set(result);

                for (int j = 0;
                        j < answerButtons.size();
                        j++) {

                    Button button = answerButtons.get(j);

                    // Prevent another answer submission.
                    button.setOnAction(null);
                    button.setMouseTransparent(true);
                    button.setFocusTraversable(false);

                    if (j == question.getCorrectAnswerIndex()) {

                        button.setStyle(
                                answerStyle(
                                        "-popup-correct", "-popup-correct-border"));

                    } else if (j == selectedIndex) {

                        button.setStyle(
                                answerStyle(
                                        "-popup-wrong", "-popup-wrong-border"));

                    } else {

                        button.setStyle(
                                answerStyle(
                                        "#FFFFFF", BORDER));
                    }
                }

                content.getChildren().setAll(feedbackCard);

                content.setAlignment(Pos.CENTER);

                scroll.setFitToHeight(true);

                feedbackCard.showResult(result);

                continueButton.setDisable(false);

                Platform.runLater(() -> {
                    content.applyCss();
                    content.layout();
                    scroll.setVvalue(0.0);
                });
            });

            answerButtons.add(option);
            answers.getChildren().add(option);
        }

        /*
         * Questions cannot be skipped before an answer
         * has been submitted.
         */
        dialog.setOnCloseRequest(event -> {
            if (submitted.get() == null) {
                event.consume();
            }
        });

        dialog.setResultConverter(
                button -> submitted.get());

        dialog.setOnShowing(event -> {

            Scene scene = pane.getScene();

            if (scene != null) {
                scene.setFill(Color.TRANSPARENT);
            }
        });

        dialog.setOnShown(event -> {

            if (ReducedMotion.isEnabledFor(owner)) {

                pane.setOpacity(1);
                pane.setScaleX(1);
                pane.setScaleY(1);

                return;
            }

            pane.setOpacity(0);
            pane.setScaleX(0.97);
            pane.setScaleY(0.97);

            FadeTransition fade =
                    new FadeTransition(
                            Motion.ms(190), pane);

            fade.setFromValue(0);
            fade.setToValue(1);

            ScaleTransition scale =
                    new ScaleTransition(
                            Motion.ms(190), pane);

            scale.setToX(1);
            scale.setToY(1);

            new ParallelTransition(
                    fade, scale).play();
        });
        LargeText.inherit(owner, pane);
        ReducedMotion.inherit(owner, pane);
        return dialog;

    }

    /**
     * Subtle backdrop over gameplay
     * while the modal question is open.
     */
    private static Rectangle installBackdrop(
            Window owner) {

        if (owner == null
                || owner.getScene() == null) {

            return null;
        }

        Parent root =
                owner.getScene().getRoot();

        if (!(root instanceof Pane pane)) {
            return null;
        }

        Rectangle shade = new Rectangle();

        shade.setManaged(false);

        shade.setFill(
                Color.rgb(51, 26, 48, 0.30));

        shade.widthProperty().bind(
                pane.widthProperty());

        shade.heightProperty().bind(
                pane.heightProperty());

        pane.getChildren().add(shade);
        shade.toFront();

        return shade;
    }

    private static void removeBackdrop(
            Rectangle backdrop) {

        if (backdrop == null) {
            return;
        }

        if (backdrop.getParent()
                instanceof Pane pane) {

            pane.getChildren().remove(backdrop);
        }

        backdrop.widthProperty().unbind();
        backdrop.heightProperty().unbind();
    }

    private static int stepsFor(
            QuestionDifficulty difficulty) {

        return switch (difficulty) {
            case EASY -> 1;
            case MEDIUM -> 2;
            case HARD -> 3;
        };
    }

    private static String badgeStyle(
            QuestionDifficulty difficulty) {

        String bg = switch (difficulty) {
            case EASY -> "#E2F4E9";
            case MEDIUM -> "#FFF1CE";
            case HARD -> "#FBE0E8";
        };

        String fg = switch (difficulty) {
            case EASY -> "#277A50";
            case MEDIUM -> "#8B651E";
            case HARD -> "#B34164";
        };

        return "-fx-background-color: " + bg + ";"
                + "-fx-background-radius: 12;"
                + "-fx-padding: 9 12;"
                + "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + fg + ";";
    }

    private static String answerStyle(
            String bg, String border) {

        return "-fx-background-color: " + bg + ";"
                + "-fx-background-radius: 12;"
                + "-fx-background-insets: 0;"
                + "-fx-border-color: " + border + ";"
                + "-fx-border-width: 1.3;"
                + "-fx-border-radius: 12;"
                + "-fx-padding: 8 14;"
                + "-fx-cursor: hand;"
                + "-fx-font-size: 13px;"
                + "-fx-text-fill: " + INK + ";";
    }

    private static String primaryButtonStyle() {

        return "-fx-background-color: " + PINK + ";"
                + "-fx-background-radius: 12;"
                + "-fx-background-insets: 0;"
                + "-fx-text-fill: -popup-action-text;"
                + "-fx-font-size: 13px;"
                + "-fx-font-weight: bold;"
                + "-fx-padding: 10 26;";
    }
}
