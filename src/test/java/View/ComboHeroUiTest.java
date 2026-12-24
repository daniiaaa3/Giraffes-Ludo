package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.EasyBoard.BoardCell;
import Model.GameBoardTopology;
import Model.GameEventListener;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.Question;
import Model.QuestionDatabaseInitializer;
import Model.QuestionRepository;
import Model.SpecialDice;
import Model.SpecialDiceCreator;
import Model.StepsDice;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Assignment 7, Bonus 2: Combo Hero end to end in the real application.
 * The challenge is started from its card on a Medium board. Dice are
 * scripted (the only thing arranged), and everything else is the real flow:
 * Roll Dice clicks, a real piece move onto a question square, the real
 * question dialog answered correctly through its buttons, the Rival's turn,
 * a real capture, and finally the real result card. Challenge progress is
 * never set by the test; it is only read.
 */
public class ComboHeroUiTest {

    private static Path homeRoot;
    private String previousHome;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-combo-ui-");
    }

    @AfterAll
    static void cleanHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // JavaFX libraries extracted there may stay locked on Windows.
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

    // ----------------------------------------------------------- helpers

    private static Object field(Object owner, Class<?> type, String name)
            throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static void place(Piece piece, int progress) throws Exception {
        Method moveTo = Piece.class.getDeclaredMethod(
                "moveTo", int.class, Piece.State.class);
        moveTo.setAccessible(true);
        moveTo.invoke(piece, progress, Piece.State.TRACK);
    }

    private static Label labelWithId(Scene scene, String id) throws Exception {
        return FxSupport.fx(() -> (Label) scene.getRoot().lookup("#" + id));
    }

    private static boolean ready(LudoApplication app, String player) {
        try {
            return FxSupport.fx(() -> {
                GameState s = (GameState) field0(app, "activeGameState");
                GameplayView v = (GameplayView) field0(app, "activeGameplayView");
                return s != null && v != null && !v.isAnimating()
                        && s.isAwaitingRoll() && !s.isResolvingLanding()
                        && s.getActivePlayer().name().equals(player)
                        && !FxSupport.button(v.getRoot(), "Roll Dice").isDisable();
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object field0(LudoApplication app, String name) {
        try {
            return field(app, LudoApplication.class, name);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Window questionDialog(Stage main) {
        for (Window window : new ArrayList<>(Window.getWindows())) {
            if (window != main && window.isShowing() && window.getScene() != null
                    && window.getScene().getRoot()
                            .lookup("#question-card-text") != null) {
                return window;
            }
        }
        return null;
    }

    /** Answers the open question dialog correctly using its real buttons. */
    private static void answerCorrectly(Stage main, List<Question> bank)
            throws Exception {
        FxSupport.waitUntil("question dialog", () -> questionDialog(main) != null,
                15_000);
        Window dialog = FxSupport.fx(() -> questionDialog(main));
        String text = FxSupport.fx(() -> ((Label) dialog.getScene().getRoot()
                .lookup("#question-card-text")).getText());
        Question question = bank.stream().filter(q -> q.getText().equals(text))
                .findFirst().orElseThrow();
        String prefix = (char) ('A' + question.getCorrectAnswerIndex()) + ".";
        FxSupport.waitUntil("answer buttons", () -> dialog.getScene().getRoot()
                .lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && b.getText() != null && b.getText().startsWith(prefix)
                        && !b.isDisable()), 5000);
        FxSupport.fx(() -> {
            for (Node n : dialog.getScene().getRoot().lookupAll(".button")) {
                if (n instanceof Button b && b.getText() != null
                        && b.getText().startsWith(prefix)) {
                    b.fire();
                    break;
                }
            }
        });
        FxSupport.waitUntil("continue enabled", () -> dialog.getScene().getRoot()
                .lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && "Continue".equals(b.getText()) && !b.isDisable()), 5000);
        FxSupport.fx(() -> {
            for (Node n : dialog.getScene().getRoot().lookupAll(".button")) {
                if (n instanceof Button b && "Continue".equals(b.getText())) {
                    b.fire();
                }
            }
        });
        FxSupport.waitUntil("dialog closed", () -> !dialog.isShowing(), 10_000);
    }

    private record Launched(LudoApplication app, Scene scene, Stage stage,
            int q, int c) { }

    /** Opens Combo Hero; returns null (and closes it) on an unusable board. */
    private static Launched tryLaunch() throws Exception {
        Scene[] sceneHolder = new Scene[1];
        Stage[] stageHolder = new Stage[1];
        LudoApplication app = new LudoApplication();
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            app.start(stage);
            stageHolder[0] = stage;
            sceneHolder[0] = stage.getScene();
        });
        Scene scene = sceneHolder[0];
        FxSupport.click(scene.getRoot(), "Challenge Mode");
        FxSupport.settle(scene);
        FxSupport.fx(() -> ((Button) scene.getRoot()
                .lookup("#start-combo-hero")).fire());
        FxSupport.settle(scene);
        GameState state = (GameState) field0(app, "activeGameState");
        PlayerEntry me = state.getPlayers().get(0);
        PlayerEntry rival = state.getPlayers().get(1);
        // ---- arrange a board position (pieces only) without special squares
        GameBoardTopology top = state.getBoardTopology();
        List<BoardCell> myPath = top.getPlayerPath(me.color());
        List<BoardCell> rivalPath = top.getPlayerPath(rival.color());
        int entry = state.getEntrySteps(me.color());
        java.util.function.Predicate<BoardCell> plain = c ->
                !top.getQuestionSquares().containsKey(c)
                && !top.getSurpriseSquares().contains(c)
                && !state.isProtectedSquare(c);
        int questionStart = -1;
        for (int p = 10; p < entry - 8 && questionStart < 0; p++) {
            BoardCell q = myPath.get(p + 3);
            if (top.getQuestionSquares().containsKey(q)
                    && !top.getSurpriseSquares().contains(q)
                    && plain.test(myPath.get(p + 4)) && plain.test(myPath.get(p + 5))
                    && plain.test(myPath.get(p + 6))) {
                questionStart = p;
            }
        }
        

        int captureStart = -1;
        for (int p = 4; p < entry - 4 && captureStart < 0; p++) {
            BoardCell landing = myPath.get(p + 3);
            int rivalProgress = rivalPath.indexOf(landing);
            if (plain.test(landing) && rivalProgress > 1
                    && rivalProgress < state.getEntrySteps(rival.color())
                    && Math.abs(p - questionStart) > 8) {
                captureStart = p;
            }
        }
        

        if (questionStart < 0 || captureStart < 0) {
            FxSupport.fx(() -> stageHolder[0].close());
            return null;
        }
        return new Launched(app, scene, stageHolder[0], questionStart, captureStart);
    }

    // -------------------------------------------------------------- test

    @Test
    void capturingAndAnsweringCorrectlyCompletesComboHeroThroughRealPlay()
            throws Exception {
        // The board layout is random, so open Combo Hero until the layout
        // offers a clean question square and a clean capture square.
        Launched launched = null;
        for (int attempt = 0; attempt < 40 && launched == null; attempt++) {
            launched = tryLaunch();
        }
        assertNotNull(launched, "no usable board in 40 attempts");
        LudoApplication app = launched.app();
        Scene scene = launched.scene();
        Stage stage = launched.stage();
        final int qStart = launched.q();
        final int cStart = launched.c();

        GameState state = (GameState) field0(app, "activeGameState");
        GameplayController controller =
                (GameplayController) field0(app, "activeController");
        assertEquals(Model.GameDifficulty.MEDIUM, state.getDifficulty());
        PlayerEntry me = state.getPlayers().get(0);
        PlayerEntry rival = state.getPlayers().get(1);

        // Scripted dice: the challenger always moves 3 (boost die 2 keeps
        // the steps unchanged); the Rival rolls a 1 and cannot leave home.
        Field diceField = GameplayController.class.getDeclaredField("dice");
        diceField.setAccessible(true);
        diceField.set(controller, new StepsDice(
                new GameplayFixture.ScriptedRandom(3, 1, 3)));
        Field specialField = GameplayController.class
                .getDeclaredField("specialDiceCreator");
        specialField.setAccessible(true);
        specialField.set(controller, new SpecialDiceCreator() {
            @Override
            protected SpecialDice createDice() {
                return () -> 2;
            }
        });

        List<String> events = new CopyOnWriteArrayList<>();
        FxSupport.fx(() -> controller.addEventListener(new GameEventListener() {
            @Override
            public void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
                events.add("capture:" + capturer.name() + ">" + victim.name());
            }

            @Override
            public void onQuestionAnswered(PlayerEntry player, boolean correct) {
                events.add("answer:" + player.name() + ":" + correct);
            }
        }));

        GameBoardTopology top = state.getBoardTopology();
        List<BoardCell> myPath = top.getPlayerPath(me.color());
        List<BoardCell> rivalPath = top.getPlayerPath(rival.color());
        final int rivalProgress = rivalPath.indexOf(myPath.get(cStart + 3));

        Piece answerer = state.getPieces(me).get(0);
        Piece hunter = state.getPieces(me).get(1);
        Piece victim = state.getPieces(rival).get(0);
        GameplayView view = (GameplayView) field0(app, "activeGameplayView");
        FxSupport.fx(() -> {
            place(answerer, qStart);
            place(hunter, cStart);
            place(victim, rivalProgress - 1);
            view.updateBoard(state);
            return null;
        });

        assertEquals("0 / 1", labelWithId(scene, "challenge-progress-count-0").getText());
        assertEquals("0 / 1", labelWithId(scene, "challenge-progress-count-1").getText());

        Path data = Path.of(System.getProperty("user.home"), ".giraffes-ludo");
        List<Question> bank = new QuestionRepository(
                QuestionDatabaseInitializer.initializeForApplication(
                        data.resolve("questions.db"),
                        data.resolve("questions.properties"))).getAllQuestions();
        assertEquals(40, bank.size(), "the original 40 questions are intact");

        Method select = GameplayController.class
                .getDeclaredMethod("handlePieceSelection", Piece.class);
        select.setAccessible(true);

        // ---- goal 1: move onto the question square and answer correctly
        FxSupport.waitUntil("challenger ready", () -> ready(app, me.name()), 10_000);
        FxSupport.click(scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("move due", state::isAwaitingMove, 10_000);
        FxSupport.fx(() -> select.invoke(controller, answerer));
        answerCorrectly(stage, bank);

        FxSupport.waitUntil("answer counted", () -> events.contains(
                "answer:" + me.name() + ":true"), 5000);
        assertEquals("1 / 1", labelWithId(scene, "challenge-progress-count-1").getText());
        assertEquals("0 / 1", labelWithId(scene, "challenge-progress-count-0").getText());
        assertFalse(resultShown(scene), "one goal is not enough");

        // ---- the Rival's turn: a 1 walks the victim one square onto the
        // square the challenger's hunter will land on
        FxSupport.waitUntil("rival ready", () -> ready(app, rival.name()), 15_000);
        FxSupport.click(scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("rival move due", state::isAwaitingMove, 10_000);
        FxSupport.fx(() -> select.invoke(controller, victim));
        assertEquals(rivalProgress, victim.getProgress());

        // ---- goal 2: a real capture
        FxSupport.waitUntil("challenger ready again",
                () -> ready(app, me.name()), 15_000);
        FxSupport.click(scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("move due", state::isAwaitingMove, 10_000);
        FxSupport.fx(() -> select.invoke(controller, hunter));

        FxSupport.waitUntil("result card", () -> resultShown(scene), 15_000);
        assertTrue(victim.isInCastle(), "the captured piece went home");
        assertEquals("CHALLENGE COMPLETE",
                labelWithId(scene, "challenge-result-heading").getText());
        assertNotNull(labelWithId(scene, "challenge-result-message"));
        assertTrue(labelWithId(scene, "challenge-result-message").getText()
                .contains("Combo complete"));
        // The events arrived from the real game, in this order.
        assertEquals(List.of("answer:" + me.name() + ":true",
                "capture:" + me.name() + ">" + rival.name()), events);
    }

    private static boolean resultShown(Scene scene) {
        try {
            return FxSupport.fx(() -> scene.getRoot()
                    .lookup("#challenge-result-heading") != null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
