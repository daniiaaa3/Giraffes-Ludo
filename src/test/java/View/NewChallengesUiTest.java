package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Model.Challenge;
import Model.ChallengeType;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.Piece;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.stage.Stage;

/**
 * Assignment 7, Bonus 2: GUI tests of the five additional challenges. Real
 * controller, real board and real dice moves drive the challenges; nothing
 * is confirmed by hand. Data goes to a temporary user home.
 */
public class NewChallengesUiTest {

    private static Path homeRoot;
    private String previousHome;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-newchallenge-ui-");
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

    private static GameplayFixture fixture(int... dice) throws Exception {
        return new GameplayFixture(GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(dice), 2);
    }

    /** Plays a real move of the piece standing at {@code progress}. */
    private static int moveFrom(GameplayFixture f, PlayerColor color,
            int progress) throws Exception {
        BoardCell cell = f.state.getBoardCellAt(color, progress).orElseThrow();
        int rolled = f.roll();
        f.awaitHighlightedAt(cell);
        f.clickHighlightedAt(cell);
        f.waitIdle();
        return rolled;
    }

    private static List<Integer> protectedProgresses(GameplayFixture f,
            PlayerColor color) {
        int entry = f.state.getEntrySteps(color);
        return java.util.stream.IntStream.rangeClosed(7, entry)
                .filter(p -> f.state.getBoardCellAt(color, p)
                        .filter(f.state::isProtectedSquare).isPresent())
                .boxed().toList();
    }

    // ------------------------------------------------------- real moves

    @Test
    void realMovesLandingOnTwoProtectedSquaresCompleteSafeZoneMission()
            throws Exception {
        GameplayFixture f = fixture(6, 2);
        try {
            PlayerEntry me = GameplayFixture.PLAYERS.get(0);
            Challenge challenge = ChallengeType.SAFE_ZONE.create(me, f.state);
            FxSupport.fx(() -> f.controller.addEventListener(challenge));

            List<Integer> safe = protectedProgresses(f, me.color());
            assertTrue(safe.size() >= 2, "the board must offer safe squares");
            // The protected squares differ from board to board, so choose
            // two whose start squares never coincide: "the piece on that
            // square" would otherwise be ambiguous.
            int first = -1;
            int second = -1;
            for (int i = 0; i < safe.size() && second < 0; i++) {
                for (int j = 0; j < safe.size(); j++) {
                    int x = safe.get(i);
                    int y = safe.get(j);
                    if (i != j && x - 6 >= 0 && y - 2 >= 0
                            && x - 6 != y - 2 && x != y - 2) {
                        first = x;
                        second = y;
                        break;
                    }
                }
            }
            assertTrue(second >= 0, "a collision-free pair of safe squares");
            final int firstSq = first;
            final int secondSq = second;
            Piece a = f.state.getPieces(me).get(0);
            Piece b = f.state.getPieces(me).get(1);
            FxSupport.fx(() -> {
                place(a, firstSq - 6);
                place(b, secondSq - 2);
                f.view.updateBoard(f.state);
                return null;
            });

            moveFrom(f, me.color(), first - 6);          // a six: lands safe
            FxSupport.waitUntil("first safe landing", () ->
                    challenge.getProgressLines().get(0).current() == 1, 5000);
            assertEquals(1, challenge.getProgressLines().get(0).current());
            assertFalse(challenge.isFinished());

            int rolled = moveFrom(f, me.color(), second - 2);  // bonus roll
            assertEquals(2, rolled, "scripted bonus roll");
            FxSupport.waitUntil("second safe landing",
                    challenge::isFinished, 5000);
            assertTrue(challenge.isSuccess(), challenge.getProgressText()
                    + " b=" + b.getProgress() + " second=" + second);
        } finally {
            FxSupport.fx(f.view::stopTimer);
        }
    }

    @Test
    void aRealMoveOntoTheHomePathCompletesHomeSprint() throws Exception {
        GameplayFixture f = fixture(3);
        try {
            PlayerEntry me = GameplayFixture.PLAYERS.get(0);
            Challenge challenge = ChallengeType.HOME_SPRINT.create(me, f.state);
            FxSupport.fx(() -> f.controller.addEventListener(challenge));
            int entry = f.state.getEntrySteps(me.color());
            Piece runner = f.state.getPieces(me).get(0);
            FxSupport.fx(() -> {
                place(runner, entry - 1);
                f.view.updateBoard(f.state);
                return null;
            });
            assertFalse(challenge.isFinished());
            moveFrom(f, me.color(), entry - 1);
            assertEquals(Piece.State.HOME_PATH, runner.getState());
            FxSupport.waitUntil("home sprint result",
                    challenge::isFinished, 5000);
            assertTrue(challenge.isSuccess(), challenge.getProgressText());
        } finally {
            FxSupport.fx(f.view::stopTimer);
        }
    }

    @Test
    void movingOnePieceOntoAnotherCompletesDoubleBlockMaster()
            throws Exception {
        GameplayFixture f = fixture(3);
        try {
            PlayerEntry me = GameplayFixture.PLAYERS.get(0);
            Challenge challenge = ChallengeType.DOUBLE_BLOCK.create(me, f.state);
            FxSupport.fx(() -> f.controller.addEventListener(challenge));
            Piece a = f.state.getPieces(me).get(0);
            Piece b = f.state.getPieces(me).get(1);
            FxSupport.fx(() -> {
                place(a, 14);
                place(b, 11);
                f.view.updateBoard(f.state);
                return null;
            });
            assertFalse(challenge.isFinished());
            moveFrom(f, me.color(), 11);
            assertEquals(a.getProgress(), b.getProgress());
            FxSupport.waitUntil("double block result",
                    challenge::isFinished, 5000);
            assertTrue(challenge.isSuccess(), challenge.getProgressText());
        } finally {
            FxSupport.fx(f.view::stopTimer);
        }
    }

    // ------------------------------------------------- screens and panel

    private static Scene launch() throws Exception {
        Scene[] holder = new Scene[1];
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            new LudoApplication().start(stage);
            holder[0] = stage.getScene();
        });
        return holder[0];
    }

    @Test
    void everyOneOfTheSevenChallengesCanBeStartedFromItsCard() throws Exception {
        for (ChallengeType type : ChallengeType.values()) {
            Scene scene = launch();
            FxSupport.click(scene.getRoot(), "Challenge Mode");
            FxSupport.settle(scene);
            String id = "start-" + type.name().toLowerCase().replace('_', '-');
            FxSupport.fx(() -> ((Button) scene.getRoot().lookup("#" + id)).fire());
            FxSupport.settle(scene);

            assertNotNull(FxSupport.fx(() -> scene.getRoot()
                    .lookup("#challenge-progress-bar")), type.getTitle());
            assertFalse(FxSupport.find(scene.getRoot(), n -> n instanceof Label l
                    && type.getTitle().equals(l.getText())).isEmpty(),
                    "the panel names " + type.getTitle());
            assertNotNull(FxSupport.button(scene.getRoot(), "Restart Challenge"));
            // Challenge matches cannot be saved.
            assertTrue(FxSupport.find(scene.getRoot(), n -> n instanceof Button b
                    && "Save Game".equals(b.getText()) && FxSupport.shown(n))
                    .isEmpty(), type.getTitle());
            FxSupport.closeAllWindows();
        }
    }

    @Test
    void comboHeroShowsTwoIndependentProgressBars() throws Exception {
        Scene scene = launch();
        FxSupport.click(scene.getRoot(), "Challenge Mode");
        FxSupport.settle(scene);
        FxSupport.fx(() -> ((Button) scene.getRoot().lookup("#start-combo-hero"))
                .fire());
        FxSupport.settle(scene);
        List<javafx.scene.Node> bars = FxSupport.find(scene.getRoot(),
                n -> n instanceof ProgressBar && n.getStyleClass()
                        .contains("pg-progress")
                        // the turn timer (on by default) has its own bar
                        && !"turn-timer-bar".equals(n.getId()));
        assertEquals(2, bars.size());
    }
}
