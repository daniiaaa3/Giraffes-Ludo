package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.MoveResult;
import Model.Piece;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.GridPane;
import javafx.scene.shape.Circle;

/** Regression for FR-5.4: the mover must reach the victim before its return. */
public class CaptureAnimationUiTest {

    private static final PlayerEntry RED = new PlayerEntry("Red", PlayerColor.RED);
    private static final PlayerEntry GREEN = new PlayerEntry("Green", PlayerColor.GREEN);

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void captureAnimationWaitsForContact(GameDifficulty difficulty) throws Exception {
        verifyCapture(difficulty, false);
    }

    @Test
    void backwardCaptureUsesTheSameAnimationOrder() throws Exception {
        verifyCapture(GameDifficulty.EASY, true);
    }

    private static void verifyCapture(GameDifficulty difficulty, boolean backward)
            throws Exception {
        double previousSpeed = Motion.speed();
        try {
            // Run slowly enough to observe the actual intermediate FX frames.
            Motion.setSpeed(0.5);
            GameState state = GameState.forDifficulty(List.of(RED, GREEN),
                    new Random(17), difficulty);
            Piece mover = state.getPieces(RED).get(0);
            Piece victim = state.getPieces(GREEN).get(0);

            List<BoardCell> redPath = state.getBoardTopology().getPlayerPath(PlayerColor.RED);
            List<BoardCell> greenPath = state.getBoardTopology().getPlayerPath(PlayerColor.GREEN);
            int target = java.util.stream.IntStream.range(3, redPath.size() - 9)
                    .filter(i -> !state.isProtectedSquare(redPath.get(i)))
                    .filter(i -> greenPath.indexOf(redPath.get(i)) >= 0
                            && greenPath.indexOf(redPath.get(i)) < greenPath.size() - 6)
                    .findFirst().orElseThrow();
            BoardCell landing = redPath.get(target);
            int victimProgress = greenPath.indexOf(landing);
            int from = backward ? target + 3 : target - 3;

            // Arrange an actual capturable position, without changing production APIs.
            place(mover, from);
            place(victim, victimProgress);

            GameplayView view = FxSupport.fx(() -> new GameplayView(state));
            Scene scene = FxSupport.fx(() -> {
                view.updateBoard(state);
                return new Scene(view.getRoot(), 1280, 720);
            });
            FxSupport.settle(scene);
            int inset = (state.getBoardTopology().getBoardSize() - 15) / 2;
            BoardCell castle = new BoardCell(inset + 1, inset + 1);
            AtomicInteger finished = new AtomicInteger();

            FxSupport.fx(() -> {
                assertEquals(1, countAt(scene, landing, PlayerColor.GREEN));
                MoveResult move = backward
                        ? state.moveBackward(mover, 3) : state.moveForward(mover, 3);
                assertSame(victim, move.captured().orElseThrow());
                assertTrue(victim.isInCastle(), "Model capture stays immediate");

                view.animatePieceMove(state, move, finished::incrementAndGet);

                assertTrue(view.isAnimating());
                assertEquals(0, finished.get());
                assertEquals(1, countAt(scene, landing, PlayerColor.GREEN),
                        "Victim must still be displayed at the collision cell");
                assertEquals(0, countAt(scene, castle, PlayerColor.GREEN),
                        "Victim must not appear in its castle before contact");
                assertEquals(0, countAt(scene, landing, PlayerColor.RED),
                        "Mover has not yet arrived");
            });

            // Both pieces must be visible together on the landing cell, in order.
            FxSupport.waitUntil("both pieces together at contact", () ->
                    view.isAnimating() && finished.get() == 0
                    && countAt(scene, landing, PlayerColor.RED) == 1
                    && countAt(scene, landing, PlayerColor.GREEN) == 1
                    && countAt(scene, castle, PlayerColor.GREEN) == 0, 8000);

            // The return flight starts only after the mover is already there.
            FxSupport.waitUntil("victim flying back to castle", () ->
                    view.isAnimating() && finished.get() == 0
                    && countAt(scene, landing, PlayerColor.RED) == 1
                    && countAt(scene, landing, PlayerColor.GREEN) == 0
                    && countAt(scene, castle, PlayerColor.GREEN) == 0, 8000);

            FxSupport.waitUntil("both animations finished", () ->
                    !view.isAnimating() && finished.get() == 1, 8000);

            FxSupport.fx(() -> {
                assertEquals(1, countAt(scene, landing, PlayerColor.RED));
                assertEquals(0, countAt(scene, landing, PlayerColor.GREEN));
                assertEquals(1, countAt(scene, castle, PlayerColor.GREEN));
                assertTrue(victim.isInCastle());
                assertEquals(target, mover.getProgress());
            });
        } finally {
            Motion.setSpeed(previousSpeed);
        }
    }

    @Test
    void ordinaryMovementCompletesWithoutACapture() throws Exception {
        GameState state = GameState.forDifficulty(List.of(RED, GREEN),
                new Random(17), GameDifficulty.EASY);
        Piece mover = state.getPieces(RED).get(0);
        place(mover, 3);
        GameplayView view = FxSupport.fx(() -> new GameplayView(state));
        Scene scene = FxSupport.fx(() -> {
            view.updateBoard(state);
            return new Scene(view.getRoot(), 1280, 720);
        });
        FxSupport.settle(scene);
        AtomicInteger finished = new AtomicInteger();
        FxSupport.fx(() -> {
            MoveResult move = state.moveForward(mover, 3);
            assertFalse(move.isCapture());
            view.animatePieceMove(state, move, finished::incrementAndGet);
        });
        FxSupport.waitUntil("ordinary move", () ->
                !view.isAnimating() && finished.get() == 1, 8000);
        FxSupport.fx(() -> {
            assertEquals(1, countAt(scene, state.getBoardCell(mover).orElseThrow(),
                    PlayerColor.RED));
            assertEquals(1, countAt(scene, new BoardCell(1, 1), PlayerColor.GREEN));
        });
    }

    @Test
    void controllerKeepsTurnLockedUntilCaptureReturnsToCastle() throws Exception {
        double previousSpeed = Motion.speed();
        GameplayFixture fixture = new GameplayFixture(GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(3), 2);
        try {
            PlayerEntry attacker = GameplayFixture.PLAYERS.get(0);
            PlayerEntry defender = GameplayFixture.PLAYERS.get(1);
            Piece mover = fixture.state.getPieces(attacker).get(0);
            Piece victim = fixture.state.getPieces(defender).get(0);
            List<BoardCell> attackerPath = fixture.state.getBoardTopology()
                    .getPlayerPath(attacker.color());
            List<BoardCell> defenderPath = fixture.state.getBoardTopology()
                    .getPlayerPath(defender.color());
            int target = java.util.stream.IntStream.range(3, 30)
                    .filter(i -> !fixture.state.isProtectedSquare(attackerPath.get(i)))
                    .filter(i -> defenderPath.indexOf(attackerPath.get(i)) >= 0
                            && defenderPath.indexOf(attackerPath.get(i)) < defenderPath.size() - 6)
                    .findFirst().orElseThrow();
            BoardCell landing = attackerPath.get(target);
            BoardCell castle = GameplayFixture.castleCell(defender.color(), victim.getId());
            FxSupport.fx(() -> {
                place(mover, target - 3);
                place(victim, defenderPath.indexOf(landing));
                fixture.view.updateBoard(fixture.state);
                return null;
            });

            fixture.roll();
            Motion.setSpeed(0.5);
            int highlighted = fixture.highlightedIndexAt(attackerPath.get(target - 3));
            assertTrue(highlighted >= 0);
            // Click and inspect the same FX turn before the first animation pulse.
            FxSupport.fx(() -> {
                fixture.clickHighlighted(highlighted);
                assertTrue(fixture.view.isAnimating());
                assertTrue(fixture.rollButton().isDisabled());
                assertEquals(attacker, fixture.state.getActivePlayer());
                assertEquals(1, countAt(fixture.scene, landing, defender.color()));
                assertEquals(0, countAt(fixture.scene, castle, defender.color()));
                return null;
            });

            FxSupport.waitUntil("capture return still locks input", () ->
                    fixture.view.isAnimating()
                    && fixture.rollButton().isDisabled()
                    && fixture.state.getActivePlayer().equals(attacker)
                    && countAt(fixture.scene, landing, attacker.color()) == 1
                    && countAt(fixture.scene, landing, defender.color()) == 0
                    && countAt(fixture.scene, castle, defender.color()) == 0, 8000);

            fixture.waitIdle();
            FxSupport.fx(() -> {
                assertEquals(defender, fixture.state.getActivePlayer());
                assertFalse(fixture.rollButton().isDisabled());
                assertEquals(1, countAt(fixture.scene, castle, defender.color()));
                assertTrue(fixture.message().contains("Capture!"));
            });
        } finally {
            Motion.setSpeed(previousSpeed);
            FxSupport.fx(fixture.view::stopTimer);
        }
    }

    private static void place(Piece piece, int progress) throws Exception {
        Method moveTo = Piece.class.getDeclaredMethod("moveTo", int.class, Piece.State.class);
        moveTo.setAccessible(true);
        moveTo.invoke(piece, progress, Piece.State.TRACK);
    }

    /** Count only stationary game pieces, not animation flyers or roster dots. */
    private static long countAt(Scene scene, BoardCell cell, PlayerColor color) {
        return FxSupport.find(scene.getRoot(), node -> {
            if (!(node instanceof Circle circle)
                    || !(circle.getParent() instanceof GridPane group)
                    || !("pieces".equals(group.getUserData())
                         || "advanced-pieces".equals(group.getUserData()))) {
                return false;
            }
            Node square = group.getParent();
            Integer row = GridPane.getRowIndex(square);
            Integer col = GridPane.getColumnIndex(square);
            return cell.row() == (row == null ? 0 : row)
                    && cell.col() == (col == null ? 0 : col)
                    && color.name().equals(GameplayFixture.colorOf(circle));
        }).size();
    }
}
