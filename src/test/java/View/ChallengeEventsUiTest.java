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
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.CaptureChallenge;
import Model.Challenge;
import Model.EasyBoard.BoardCell;
import Model.GameBoardTopology;
import Model.GameDifficulty;
import Model.GameEventListener;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.QuizMasterChallenge;
import Model.StepsDice;
import Model.TurnRollRules.Outcome;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Assignment 7, Bonus 2: the real controller reports real game events, and
 * the challenges react to them without any manual confirmation.
 */
public class ChallengeEventsUiTest {

    private static Path homeRoot;
    private String previousHome;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-challenge-ui-");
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

    private static void place(Piece piece, int progress) throws Exception {
        Method moveTo = Piece.class.getDeclaredMethod(
                "moveTo", int.class, Piece.State.class);
        moveTo.setAccessible(true);
        moveTo.invoke(piece, progress, Piece.State.TRACK);
    }

    /** Records every event the controller reports. */
    private static final class Recorder implements GameEventListener {
        final List<String> events = new CopyOnWriteArrayList<>();
        final AtomicInteger settled = new AtomicInteger();

        @Override
        public void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
            events.add("capture:" + capturer.name() + ">" + victim.name());
        }

        @Override
        public void onTurnCompleted(PlayerEntry player) {
            events.add("turn:" + player.name());
        }

        @Override
        public void onQuestionAnswered(PlayerEntry player, boolean correct) {
            events.add("answer:" + player.name());
        }

        @Override
        public void onGameOver() {
            events.add("gameover");
        }

        @Override
        public void onEffectsSettled() {
            settled.incrementAndGet();
        }
    }

    // ------------------------------------------------------------- capture

    @Test
    void aRealCaptureCompletesTheCaptureChallengeAutomatically()
            throws Exception {
        double previousSpeed = Motion.speed();
        GameplayFixture fixture = new GameplayFixture(
                GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(3), 2);
        try {
            PlayerEntry attacker = GameplayFixture.PLAYERS.get(0);
            PlayerEntry defender = GameplayFixture.PLAYERS.get(1);
            CaptureChallenge challenge = new CaptureChallenge(attacker, 20);
            Recorder recorder = new Recorder();
            FxSupport.fx(() -> {
                fixture.controller.addEventListener(challenge);
                fixture.controller.addEventListener(recorder);
            });

            Piece mover = fixture.state.getPieces(attacker).get(0);
            Piece victim = fixture.state.getPieces(defender).get(0);
            List<BoardCell> attackerPath = fixture.state.getBoardTopology()
                    .getPlayerPath(attacker.color());
            List<BoardCell> defenderPath = fixture.state.getBoardTopology()
                    .getPlayerPath(defender.color());
            int target = java.util.stream.IntStream.range(3, 30)
                    .filter(i -> !fixture.state.isProtectedSquare(
                            attackerPath.get(i)))
                    .filter(i -> defenderPath.indexOf(attackerPath.get(i)) >= 0
                            && defenderPath.indexOf(attackerPath.get(i))
                                    < defenderPath.size() - 6)
                    .findFirst().orElseThrow();
            BoardCell landing = attackerPath.get(target);
            FxSupport.fx(() -> {
                place(mover, target - 3);
                place(victim, defenderPath.indexOf(landing));
                fixture.view.updateBoard(fixture.state);
                return null;
            });

            assertFalse(challenge.isFinished());
            fixture.roll();
            int highlighted = fixture.highlightedIndexAt(
                    attackerPath.get(target - 3));
            assertTrue(highlighted >= 0);
            FxSupport.fx(() -> fixture.clickHighlighted(highlighted));
            fixture.waitIdle();

            assertTrue(challenge.isSuccess(),
                    "a real capture must complete the challenge");
            assertTrue(recorder.events.contains("capture:Dania>Marwa"),
                    recorder.events.toString());
            assertTrue(recorder.settled.get() > 0,
                    "the controller reports when the game is at rest");
            assertTrue(victim.isInCastle());
        } finally {
            Motion.setSpeed(previousSpeed);
            FxSupport.fx(fixture.view::stopTimer);
        }
    }

    // --------------------------------------------------------- turn limit

    @Test
    void completedTurnsAreReportedAndTheTurnLimitFailsTheChallenge()
            throws Exception {
        // Only ones are rolled: nobody can leave the castle, so every
        // roll simply passes the turn.
        GameplayFixture fixture = new GameplayFixture(
                GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(
                        1, 1, 1, 1, 1, 1, 1, 1, 1, 1), 2);
        try {
            PlayerEntry challenger = GameplayFixture.PLAYERS.get(0);
            CaptureChallenge challenge = new CaptureChallenge(challenger, 3);
            Recorder recorder = new Recorder();
            FxSupport.fx(() -> {
                fixture.controller.addEventListener(challenge);
                fixture.controller.addEventListener(recorder);
            });

            fixture.roll();                         // Dania, turn 1
            assertEquals(2, challenge.getTurnsRemaining(),
                    "one of three turns used");
            fixture.roll();                         // Marwa
            assertEquals(2, challenge.getTurnsRemaining(),
                    "the rival's turn is not counted");
            fixture.roll();                         // Dania, turn 2
            assertFalse(challenge.isFinished());
            fixture.roll();                         // Marwa
            fixture.roll();                         // Dania, turn 3

            assertEquals(Challenge.Status.FAILED, challenge.getStatus());
            assertEquals(3, recorder.events.stream()
                    .filter("turn:Dania"::equals).count());
            assertEquals(2, recorder.events.stream()
                    .filter("turn:Marwa"::equals).count());
        } finally {
            FxSupport.fx(fixture.view::stopTimer);
        }
    }

    // ----------------------------------------------------------- quiz event

    @Test
    void answeringARealQuestionIsReportedToTheQuizChallenge()
            throws Exception {
        List<PlayerEntry> players = List.of(
                new PlayerEntry("Marwa", PlayerColor.RED),
                new PlayerEntry("Rival", PlayerColor.BLUE));
        GameState game = GameState.forDifficulty(
                players, new Random(42) {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                }, GameDifficulty.MEDIUM);
        PlayerEntry challenger = game.getActivePlayer();
        QuizMasterChallenge quiz = new QuizMasterChallenge(challenger, 3);
        Recorder recorder = new Recorder();

        GameBoardTopology topology = game.getBoardTopology();
        List<BoardCell> path = topology.getPlayerPath(challenger.color());
        int target = 20;
        // One question square exactly where the piece will land, and no
        // surprise squares, so exactly one dialog opens.
        setField(topology, "questionSquares",
                Map.copyOf(Map.of(path.get(target), GameDifficulty.EASY)));
        setField(topology, "surpriseSquares", Set.of());
        Piece piece = game.getPieces(challenger).get(0);
        Method placeAt = GameState.class.getDeclaredMethod(
                "placeAt", Piece.class, int.class);
        placeAt.setAccessible(true);
        placeAt.invoke(game, piece, target - 6);
        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(challenger, 6, 2));

        GameplayView view = FxSupport.fx(() -> new GameplayView(game));
        Stage stage = FxSupport.fx(() -> {
            Stage s = new Stage();
            s.setScene(new Scene(view.getRoot(), 1280, 720));
            s.show();
            return s;
        });
        GameplayController controller = FxSupport.fx(() ->
                new GameplayController(view, game, new StepsDice()));
        FxSupport.fx(() -> {
            controller.addEventListener(quiz);
            controller.addEventListener(recorder);
        });

        Method select = GameplayController.class.getDeclaredMethod(
                "handlePieceSelection", Piece.class);
        select.setAccessible(true);
        FxSupport.fx(() -> select.invoke(controller, piece));

        // A real question dialog opens (questions come from the database).
        Window[] dialog = new Window[1];
        Button[] buttons = new Button[2];
        FxSupport.waitUntil("question dialog", () -> {
            for (Window w : new ArrayList<>(Window.getWindows())) {
                if (w == stage || !w.isShowing() || w.getScene() == null) {
                    continue;
                }
                Parent root = w.getScene().getRoot();
                Button answer = null;
                Button next = null;
                for (var node : root.lookupAll(".button")) {
                    if (node instanceof Button b && b.getText() != null) {
                        if (b.getText().startsWith("A.")) {
                            answer = b;
                        }
                        if ("Continue".equals(b.getText())) {
                            next = b;
                        }
                    }
                }
                if (answer != null && next != null) {
                    dialog[0] = w;
                    buttons[0] = answer;
                    buttons[1] = next;
                    return true;
                }
            }
            return false;
        }, 15_000);
        assertNotNull(dialog[0]);
        FxSupport.fx(() -> {
            buttons[0].fire();
            buttons[1].fire();
        });
        FxSupport.waitUntil("game resumes", () ->
                !dialog[0].isShowing() && !view.isAnimating()
                && recorder.settled.get() > 0, 20_000);

        assertEquals(1, recorder.events.stream()
                .filter("answer:Marwa"::equals).count(), recorder.events.toString());
        assertEquals(1, quiz.getCorrectAnswers() + quiz.getWrongAnswers(),
                "the answer reached the challenge exactly once");
        assertEquals(quiz.getCorrectAnswers() == 1, quiz.getProgress() > 0);
        FxSupport.fx(() -> {
            view.stopTimer();
            stage.close();
        });
    }

    private static void setField(Object target, String name, Object value)
            throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
