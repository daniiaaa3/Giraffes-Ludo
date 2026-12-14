
package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Controller.QuestionController;

import Model.Question;
import Model.QuestionDifficulty;
import Model.QuestionEngine;
import Model.QuestionRepository;
import Model.QuestionResultEvent;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Window;

/**
 * Automated UI tests for animated question cards.
 *
 * Iteration: 3
 */
public class QuestionCardUiTest {

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    private Node findNode(Node root, String id) {

        return FxSupport.find(
                root,
                node -> id.equals(node.getId()))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private String labelText(Node root, String id) {

        Node node = findNode(root, id);

        assertNotNull(node);

        return ((Label) node).getText();
    }

    private Node findDialog() {

        for (Window window : Window.getWindows()) {

            if (!window.isShowing()
                    || window.getScene() == null) {

                continue;
            }

            Node root = window.getScene().getRoot();

            if (findNode(root, "question-card") != null
                    || findNode(root,
                            "question-result-card") != null) {

                return root;
            }
        }

        return null;
    }

    private void verifyQuestion(
            QuestionDifficulty difficulty,
            boolean correct,
            int expectedSteps) throws Exception {

        QuestionController controller =
                new QuestionController(
                        new QuestionEngine(
                                new QuestionRepository()));

        AtomicInteger notifications =
                new AtomicInteger();

        FxSupport.fx(() -> controller.addObserver(
                event -> notifications.incrementAndGet()));

        FutureTask<Optional<QuestionResultEvent>> task =
                new FutureTask<>(() ->
                        new QuestionDialog(controller)
                                .showQuestion(difficulty, null));

        try {

            Platform.runLater(task);

            FxSupport.waitUntil(
                    "question dialog opened",
                    () -> {

                        Node root = findDialog();

                        return root != null
                                && findNode(root,
                                        "question-card") != null;
                    },
                    10000);

            FxSupport.fx(() -> {

                Node root = findDialog();

                assertNotNull(root);

                Question question =
                        controller.getActiveQuestion();

                assertNotNull(question);

                assertEquals(
                        difficulty,
                        question.getDifficulty());

                assertEquals(
                        question.getText(),
                        labelText(
                                root,
                                "question-card-text"));

                assertTrue(labelText(
                        root,
                        "question-card-difficulty")
                        .contains(difficulty.name()));

                Button continueButton =
                        FxSupport.button(root, "Continue");

                assertTrue(continueButton.isDisabled());

                continueButton.fire();

                assertTrue(controller.hasActiveQuestion());
                assertEquals(0, notifications.get());

                int selectedIndex = correct
                        ? question.getCorrectAnswerIndex()
                        : (question.getCorrectAnswerIndex()
                                + 1) % 4;

                String prefix =
                        String.valueOf(
                                (char) ('A' + selectedIndex))
                        + ".";

                Button answer = (Button) FxSupport.find(
                        root,
                        node -> node instanceof Button b
                                && b.getText() != null
                                && b.getText().startsWith(prefix))
                        .stream()
                        .findFirst()
                        .orElseThrow();

                answer.fire();

                assertFalse(controller.hasActiveQuestion());

                assertEquals(1, notifications.get());

                // A second click must not submit again.
                answer.fire();

                assertEquals(1, notifications.get());

                assertNull(findNode(
                        root, "question-card"));

                Node resultCard = findNode(
                        root, "question-result-card");

                assertNotNull(resultCard);
                assertTrue(resultCard.isVisible());

                assertEquals(
                        correct
                            ? "Correct Answer!"
                            : "Not Quite!",
                        labelText(
                                root,
                                "question-result-title"));

                String movementText =
                        (expectedSteps > 0 ? "+" : "")
                        + expectedSteps
                        + (Math.abs(expectedSteps) == 1
                            ? " STEP" : " STEPS");

                assertEquals(
                        movementText,
                        labelText(
                                root,
                                "question-result-movement"));

                String feedback = labelText(
                        root,
                        "question-result-feedback");

                assertTrue(feedback.contains(
                        correct
                            ? "Move forward"
                            : "Move backward"));

                if (!correct) {

                    assertTrue(feedback.contains(
                            question.getAnswers().get(
                                    question.getCorrectAnswerIndex())));
                }

                assertEquals(
                        "Source: " + question.getSource(),
                        labelText(
                                root,
                                "question-result-source"));

                assertFalse(continueButton.isDisabled());
            });

            FxSupport.waitUntil(
                    "result animation completed",
                    () -> {

                        Node root = findDialog();

                        if (root == null) {
                            return false;
                        }

                        Node card = findNode(
                                root, "question-result-card");

                        return card != null
                                && card.getOpacity() >= 0.999
                                && card.getScaleX() >= 0.999;
                    },
                    5000);

            FxSupport.fx(() -> {

                Node root = findDialog();

                assertNotNull(root);

                FxSupport.button(
                        root, "Continue").fire();
            });

            Optional<QuestionResultEvent> result =
                    task.get(10, TimeUnit.SECONDS);

            assertTrue(result.isPresent());

            assertEquals(
                    correct,
                    result.get().isCorrect());

            assertEquals(
                    expectedSteps,
                    result.get().getMovementSteps());

            assertEquals(1, notifications.get());

        } finally {

            FxSupport.closeAllWindows();
        }
    }

    @Test
    void easyCorrectAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.EASY, true, 1);
    }

    @Test
    void easyWrongAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.EASY, false, -1);
    }

    @Test
    void mediumCorrectAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.MEDIUM, true, 2);
    }

    @Test
    void mediumWrongAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.MEDIUM, false, -2);
    }

    @Test
    void hardCorrectAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.HARD, true, 3);
    }

    @Test
    void hardWrongAnswer() throws Exception {

        verifyQuestion(
                QuestionDifficulty.HARD, false, -3);
    }
}
