package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameDifficulty;
import Model.GameState;
import Model.Piece;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

/**
 * Assignment 7, Bonus 2: real GUI tests of the Challenge Mode screens
 * and of playing a challenge from start to result.
 */
public class ChallengeModeUiTest {

    private static Path homeRoot;
    private String previousHome;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-challenge-mode-");
    }

    @AfterAll
    static void cleanHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // Locked JavaFX libraries may stay behind on Windows.
        }
    }

    @BeforeEach
    void isolateData() throws Exception {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home",
                Files.createTempDirectory(homeRoot, "home-").toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        System.setProperty("user.home", previousHome);
    }

    private static final class Running {
        final LudoApplication app = new LudoApplication();
        Scene scene;
    }

    private static Running launch() throws Exception {
        Running r = new Running();
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            r.app.start(stage);
            r.scene = stage.getScene();
        });
        return r;
    }

    private static Object field(Running r, String name) {
        try {
            Field f = LudoApplication.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(r.app);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static GameState state(Running r) {
        return (GameState) field(r, "activeGameState");
    }

    private static Label labelWithId(Running r, String id) {
        return (Label) FxSupport.find(r.scene.getRoot(),
                n -> n instanceof Label && id.equals(n.getId())).get(0);
    }

    private static boolean hasButton(Running r, String text) {
        return !FxSupport.find(r.scene.getRoot(), n -> n instanceof Button b
                && text.equals(b.getText()) && FxSupport.shown(n)).isEmpty();
    }

    private static void openChallengeScreen(Running r) throws Exception {
        FxSupport.click(r.scene.getRoot(), "Challenge Mode");
        FxSupport.settle(r.scene);
    }

    private static void start(Running r, String buttonId) throws Exception {
        FxSupport.fx(() -> ((Button) r.scene.getRoot().lookup("#" + buttonId))
                .fire());
        FxSupport.settle(r.scene);
    }

    // ---------------------------------------------------------- menu/cards

    @Test
    void mainMenuOffersChallengeModeAndEverythingFitsTheMinimumWindow()
            throws Exception {
        Running r = launch();
        FxSupport.fx(() -> {
            Stage stage = (Stage) r.scene.getWindow();
            stage.setWidth(850);
            stage.setHeight(600);
        });
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> {
            for (String label : new String[] {"New Game", "Continue Game",
                    "Challenge Mode", "Game History", "Question Management"}) {
                Button b = FxSupport.button(r.scene.getRoot(), label);
                javafx.geometry.Bounds bounds =
                        b.localToScene(b.getBoundsInLocal());
                assertTrue(bounds.getMinY() >= 0
                        && bounds.getMaxY() <= r.scene.getHeight() + 0.5
                        && bounds.getMaxX() <= r.scene.getWidth() + 0.5,
                        label + " must be fully visible: " + bounds + " in "
                        + r.scene.getWidth() + "x" + r.scene.getHeight());
            }
        });
    }

    @Test
    void challengeScreenShowsBothChallengeCardsAndABackButton()
            throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        FxSupport.fx(() -> {
            assertNotNull(r.scene.getRoot().lookup("#start-capture"));
            assertNotNull(r.scene.getRoot().lookup("#start-quiz-master"));
            assertTrue(FxSupport.find(r.scene.getRoot(),
                    n -> n instanceof Label l && "Capture Challenge"
                            .equals(l.getText())).size() == 1);
            assertTrue(FxSupport.find(r.scene.getRoot(),
                    n -> n instanceof Label l && "Quiz Master Challenge"
                            .equals(l.getText())).size() == 1);
        });
        FxSupport.click(r.scene.getRoot(), "Back to Main Menu");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> assertNotNull(
                FxSupport.button(r.scene.getRoot(), "New Game")));
    }

    @SuppressWarnings("unchecked")
    private static List<String> difficultiesOf(List<Node> boxes, String title) {
        return boxes.stream().map(b -> (ComboBox<String>) b)
                .filter(b -> (title + " difficulty").equals(b.getAccessibleText()))
                .findFirst().orElseThrow().getItems();
    }

    @Test
    void quizMasterOffersOnlyDifficultiesWithQuestionSquares()
            throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        FxSupport.fx(() -> {
            List<Node> boxes = FxSupport.find(r.scene.getRoot(),
                    n -> n instanceof ComboBox);
            // One difficulty selector per challenge card.
            assertEquals(Model.ChallengeType.values().length, boxes.size());
            assertEquals(List.of("Easy", "Medium", "Hard"),
                    difficultiesOf(boxes, "Capture Challenge"));
            assertEquals(List.of("Medium", "Hard"),
                    difficultiesOf(boxes, "Quiz Master Challenge"));
            assertEquals(List.of("Medium", "Hard"),
                    difficultiesOf(boxes, "Perfect Quiz Streak"));
            assertEquals(List.of("Medium", "Hard"),
                    difficultiesOf(boxes, "Combo Hero"));
            assertEquals(List.of("Easy", "Medium", "Hard"),
                    difficultiesOf(boxes, "Double Block Master"));
        });
    }

    @Test
    void aMissingOrClashingNameIsRejectedOnTheChallengeScreen()
            throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        for (String bad : new String[] {"", "   ", "rival"}) {
            FxSupport.fx(() -> {
                ((TextField) FxSupport.find(r.scene.getRoot(),
                        n -> n instanceof TextField).get(0)).setText(bad);
            });
            start(r, "start-capture");
            FxSupport.fx(() -> {
                assertNotNull(r.scene.getRoot().lookup("#start-capture"),
                        "still on the challenge screen for '" + bad + "'");
                assertTrue(FxSupport.find(r.scene.getRoot(),
                        n -> n instanceof Label l && l.isVisible()
                                && l.getText() != null
                                && l.getText().endsWith(".")
                                && l.getStyle().contains("C0334F")).size() == 1);
            });
        }
    }

    // ------------------------------------------------------------ playing

    @Test
    void startingCaptureChallengeShowsProgressAndOrdinaryGameplay()
            throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        start(r, "start-capture");

        FxSupport.fx(() -> {
            GameState state = state(r);
            assertNotNull(state, "a real match is running");
            assertEquals(GameDifficulty.EASY, state.getDifficulty());
            assertEquals("Challenger", state.getActivePlayer().name());
            assertEquals(2, state.getPlayers().size());
            assertEquals("Turns left: 20 of 20",
                    labelWithId(r, "challenge-progress-text").getText());
            assertEquals("In progress",
                    labelWithId(r, "challenge-status").getText());
            ProgressBar bar = (ProgressBar)
                    r.scene.getRoot().lookup("#challenge-progress-bar");
            assertTrue(bar.getProgress() < 0.1);
            assertFalse(FxSupport.button(r.scene.getRoot(), "Roll Dice")
                    .isDisable());
            assertNotNull(FxSupport.button(r.scene.getRoot(), "Restart Challenge"));
            assertFalse(hasButton(r, "Save Game"),
                    "challenge matches cannot be saved");
        });
    }

    @Test
    void quizMasterShowsItsOwnProgressOnAQuestionBoard() throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        start(r, "start-quiz-master");
        FxSupport.fx(() -> {
            assertEquals(GameDifficulty.MEDIUM, state(r).getDifficulty());
            assertFalse(state(r).getBoardTopology().getQuestionSquares()
                    .isEmpty());
            assertEquals("Correct answers: 0 / 3",
                    labelWithId(r, "challenge-progress-text").getText());
        });
    }

    @Test
    void turnsLeftCountsDownAfterTheChallengersTurns() throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        start(r, "start-capture");
        // Every piece starts in the castle, so any roll but a 6 just passes
        // the turn. Roll until one full challenger turn has completed.
        int before = state(r).getCompletedTurns(state(r).getPlayers().get(0));
        for (int i = 0; i < 60 && state(r).getCompletedTurns(
                state(r).getPlayers().get(0)) == before; i++) {
            playOneStep(r);
        }
        String text = FxSupport.fx(() ->
                labelWithId(r, "challenge-progress-text").getText());
        int left = 20 - state(r).getCompletedTurns(
                state(r).getPlayers().get(0));
        assertTrue(text.equals("Turns left: " + left + " of 20")
                || text.startsWith("Captured on turn"), text);
    }

    /** Rolls once, or moves the first movable piece when a move is due. */
    private static void playOneStep(Running r) throws Exception {
        GameState state = state(r);
        if (state == null) {
            return;
        }
        if (FxSupport.fx(state::isAwaitingMove)) {
            GameplayController controller =
                    (GameplayController) field(r, "activeController");
            Method select = GameplayController.class.getDeclaredMethod(
                    "handlePieceSelection", Piece.class);
            select.setAccessible(true);
            FxSupport.fx(() -> select.invoke(controller,
                    state.getSelectablePieces().get(0)));
        } else if (hasRollButton(r)) {
            FxSupport.click(r.scene.getRoot(), "Roll Dice");
        }
        FxSupport.waitUntil("step finished", () ->
                state(r) != state || state.isGameOver()
                || (!r.scene.getRoot().lookupAll(".button").isEmpty()
                        && settled(r, state)), 15_000);
    }

    private static boolean hasRollButton(Running r) throws Exception {
        return FxSupport.fx(() -> hasButton(r, "Roll Dice"));
    }

    private static boolean settled(Running r, GameState state) {
        GameplayView view = (GameplayView) field(r, "activeGameplayView");
        if (view == null) {
            return true;
        }
        return !view.isAnimating() && (state.isAwaitingMove()
                || !FxSupport.button(r.scene.getRoot(), "Roll Dice")
                        .isDisable());
    }

    @Test
    void aChallengeAlwaysEndsWithAResultCardAndRestartAndMenuWork()
            throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        start(r, "start-capture");

        // Play with real dice and moves until the challenge ends: either
        // by a capture (success) or by running out of turns (failure).
        for (int i = 0; i < 1500 && !FxSupport.fx(() ->
                hasButton(r, "Restart Challenge")
                && hasButton(r, "Back to Main Menu")); i++) {
            playOneStep(r);
        }
        FxSupport.waitUntil("result card", () ->
                hasButton(r, "Back to Main Menu")
                && hasButton(r, "Restart Challenge")
                && r.scene.getRoot().lookup("#challenge-result-heading")
                        != null, 15_000);

        FxSupport.fx(() -> {
            String heading =
                    labelWithId(r, "challenge-result-heading").getText();
            assertTrue(heading.equals("CHALLENGE COMPLETE")
                    || heading.equals("CHALLENGE FAILED"), heading);
            assertFalse(labelWithId(r, "challenge-result-message")
                    .getText().isBlank());
            assertFalse(labelWithId(r, "challenge-result-summary")
                    .getText().isBlank());
        });

        // Restart Challenge starts a brand-new attempt.
        FxSupport.click(r.scene.getRoot(), "Restart Challenge");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> {
            assertEquals("Turns left: 20 of 20",
                    labelWithId(r, "challenge-progress-text").getText());
            assertEquals(0, state(r).getCompletedTurns(
                    state(r).getPlayers().get(0)));
        });

        // The in-game restart button also works mid-challenge.
        FxSupport.click(r.scene.getRoot(), "Restart Challenge");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> assertEquals("Turns left: 20 of 20",
                labelWithId(r, "challenge-progress-text").getText()));
    }

    @Test
    void backToMainMenuIsOfferedOnTheResultCard() throws Exception {
        Running r = launch();
        openChallengeScreen(r);
        start(r, "start-capture");
        for (int i = 0; i < 1500 && !FxSupport.fx(() ->
                hasButton(r, "Back to Main Menu")
                && hasButton(r, "Restart Challenge")); i++) {
            playOneStep(r);
        }
        FxSupport.waitUntil("result card", () ->
                r.scene.getRoot().lookup("#challenge-result-heading") != null,
                15_000);
        FxSupport.click(r.scene.getRoot(), "Back to Main Menu");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> {
            assertNotNull(FxSupport.button(r.scene.getRoot(), "New Game"));
            assertNotNull(FxSupport.button(r.scene.getRoot(), "Challenge Mode"));
        });
    }
}
