package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;
import java.util.List;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Tests surprise event probabilities and selection.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public class SurpriseEventTest {

    private SurpriseEvent selectAt(int value) {
        Random fixedRandom = new Random() {
            @Override
            public int nextInt(int bound) {
                assertEquals(100, bound);
                return value;
            }
        };

        return new SurpriseEventSelector(fixedRandom)
                .selectEvent();
    }

    @Test
    void totalProbabilityIs100() {
        int total = Arrays.stream(SurpriseEvent.values())
                .mapToInt(SurpriseEvent::getProbability)
                .sum();

        assertEquals(100, total);
    }

    @Test
    void selectsDirectToFinish() {
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(0));
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(9));
    }

    @Test
    void selectsOpponentBackward() {
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(10));
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(19));
    }

    @Test
    void selectsReturnToCastle() {
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(20));
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(29));
    }

    @Test
    void selectsBackwardThree() {
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(30));
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(59));
    }

    @Test
    void selectsSkipNextTurn() {
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(60));
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(89));
    }

    @Test
    void selectsUltraBoostBonusTurn() {
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(90));
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(99));
    }

    @Test
    void rejectsNullRandom() {
        assertThrows(NullPointerException.class,
                () -> new SurpriseEventSelector(null));
    }

    @Test
    void everyPossibleValueSelectsAnEvent() {
        for (int value = 0; value < 100; value++) {
            assertNotNull(selectAt(value));
        }
    }

    @Test
    void selectionMatchesRequiredDistribution() {
        int[] counts = new int[6];

        for (int value = 0; value < 100; value++) {
            SurpriseEvent event = selectAt(value);
            counts[event.ordinal()]++;
        }

        assertArrayEquals(
                new int[]{10, 10, 10, 30, 30, 10},
                counts);
    }
    @Test
    void directToFinishMovesPieceToFinalSquare() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);

        piece.moveTo(5, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result =
                handler.applyDirectToFinish(piece);

        assertTrue(piece.isFinished());

        assertEquals(
                game.getFinishSteps(PlayerColor.RED),
                result.toProgress());

        assertFalse(result.isCapture());
    }
    @Test
    void returnToCastleResetsPiecePosition() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);
        piece.moveTo(12, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result =
                handler.applyReturnToCastle(piece);

        assertTrue(piece.isInCastle());
        assertEquals(Piece.State.CASTLE, piece.getState());
        assertEquals(-1, piece.getProgress());
        assertEquals(12, result.fromProgress());
        assertEquals(-1, result.toProgress());
        assertFalse(result.isCapture());
    }

    @Test
    void cannotReturnPieceAlreadyInCastle() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyReturnToCastle(piece));
    }
}