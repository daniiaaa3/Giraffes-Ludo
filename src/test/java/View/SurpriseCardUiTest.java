
package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Model.SurpriseEvent;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Window;

/**
 * Automated tests for animated surprise cards.
 *
 * Iteration: 3
 */
public class SurpriseCardUiTest {

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    private Node findNode(
            Node root, String id) {

        return FxSupport.find(
                root,
                node -> id.equals(node.getId()))
                .stream()
                .findFirst()
                .orElseThrow();
    }

    private void verifyCard(
            SurpriseEvent event,
            String expectedTitle,
            String message) throws Exception {

        SurpriseCardView card = FxSupport.fx(
                () -> new SurpriseCardView(
                        event, message));

        AtomicInteger completed =
                new AtomicInteger();

        FxSupport.fx(() -> {

            assertEquals(event, card.getEvent());

            assertFalse(card.isRevealed());
            assertFalse(card.isRevealing());

            assertTrue(findNode(
                    card,
                    "surprise-card-back").isVisible());

            assertFalse(findNode(
                    card,
                    "surprise-card-front").isVisible());

            card.playReveal(
                    completed::incrementAndGet);

            assertTrue(card.isRevealing());
        });

        FxSupport.waitUntil(
                "surprise card revealed",
                card::isRevealed,
                5000);

        FxSupport.fx(() -> {

            assertTrue(card.isRevealed());
            assertFalse(card.isRevealing());

            assertFalse(findNode(
                    card,
                    "surprise-card-back").isVisible());

            assertTrue(findNode(
                    card,
                    "surprise-card-front").isVisible());

            Label title = (Label) findNode(
                    card, "surprise-card-title");

            Label description = (Label) findNode(
                    card, "surprise-card-message");

            assertEquals(
                    expectedTitle, title.getText());

            assertEquals(
                    message, description.getText());

            assertEquals(
                    1.0, card.getScaleX(), 0.001);

            assertEquals(1, completed.get());
        });
    }

    @Test
    void directToFinishCard() throws Exception {

        verifyCard(
                SurpriseEvent.DIRECT_TO_FINISH,
                "Direct to Finish",
                "The piece goes directly to the finish!");
    }

    @Test
    void opponentBackwardCard() throws Exception {

        verifyCard(
                SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                "Opponent Backward",
                "Choose an opponent and a piece. "
                + "Roll Steps to move it backward.");
    }

    @Test
    void returnToCastleCard() throws Exception {

        verifyCard(
                SurpriseEvent.RETURN_TO_CASTLE,
                "Return to Castle",
                "The piece returns to its castle.");
    }

    @Test
    void threeStepsBackCard() throws Exception {

        verifyCard(
                SurpriseEvent.MOVE_BACKWARD_THREE,
                "Three Steps Back",
                "The piece moves three steps backward.");
    }

    @Test
    void skipNextTurnCard() throws Exception {

        verifyCard(
                SurpriseEvent.SKIP_NEXT_TURN,
                "Skip Next Turn",
                "You lose your next turn "
                + "and any earned bonus roll.");
    }

    @Test
    void ultraBoostCard() throws Exception {

        verifyCard(
                SurpriseEvent.ULTRABOOST_BONUS_TURN,
                "UltraBoost",
                "You receive an immediate "
                + "Steps + UltraBoost roll!");
    }

    @Test
    void revealCannotRunTwice() throws Exception {

        SurpriseCardView card = FxSupport.fx(
                () -> new SurpriseCardView(
                        SurpriseEvent.DIRECT_TO_FINISH,
                        "Finish"));

        AtomicInteger completed =
                new AtomicInteger();

        FxSupport.fx(() -> {

            card.playReveal(
                    completed::incrementAndGet);

            card.playReveal(
                    completed::incrementAndGet);
        });

        FxSupport.waitUntil(
                "single reveal completed",
                card::isRevealed,
                5000);

        FxSupport.fx(() -> {

            card.playReveal(
                    completed::incrementAndGet);

            assertEquals(1, completed.get());

            assertTrue(card.isRevealed());

            assertFalse(card.isRevealing());
        });
    }

    private Node findDialog() {

        for (Window window : Window.getWindows()) {

            if (!window.isShowing()
                    || window.getScene() == null) {

                continue;
            }

            var matches = FxSupport.find(
                    window.getScene().getRoot(),
                    node -> "animated-surprise-dialog"
                            .equals(node.getId()));

            if (!matches.isEmpty()) {
                return matches.get(0);
            }
        }

        return null;
    }

    @Test
    void continueEnabledOnlyAfterReveal()
            throws Exception {

        double previousSpeed = Motion.speed();

        FxSupport.fx(() -> Motion.setSpeed(0.5));

        FutureTask<Void> dialogTask =
                new FutureTask<>(() -> {

                    SurpriseDialog.show(
                            SurpriseEvent.DIRECT_TO_FINISH,
                            "The piece goes directly to the finish!",
                            null);

                    return null;
                });

        FutureTask<Boolean> initialCheck =
                new FutureTask<>(() -> {

                    Node dialog = findDialog();

                    if (dialog == null) {
                        return false;
                    }

                    Button button = FxSupport.button(
                            dialog, "Continue");

                    SurpriseCardView card =
                            (SurpriseCardView) findNode(
                                    dialog, "surprise-card");

                    return button.isDisable()
                            && !card.isRevealed();
                });

        try {

            Platform.runLater(() -> {

                Platform.runLater(initialCheck);

                dialogTask.run();
            });

            assertTrue(initialCheck.get(
                    10, TimeUnit.SECONDS));

            FxSupport.waitUntil(
                    "Continue enabled after reveal",
                    () -> {

                        Node dialog = findDialog();

                        return dialog != null
                                && !FxSupport.button(
                                        dialog,
                                        "Continue").isDisable();
                    },
                    10000);

            FxSupport.fx(() -> {

                Node dialog = findDialog();

                assertNotNull(dialog);

                SurpriseCardView card =
                        (SurpriseCardView) findNode(
                                dialog, "surprise-card");

                assertTrue(card.isRevealed());

                FxSupport.button(
                        dialog, "Continue").fire();
            });

            dialogTask.get(
                    10, TimeUnit.SECONDS);

        } finally {

            FxSupport.fx(() -> {

                Node dialog = findDialog();

                if (dialog != null) {

                    dialog.getScene()
                            .getWindow().hide();
                }

                Motion.setSpeed(previousSpeed);
            });
        }
    }
}
