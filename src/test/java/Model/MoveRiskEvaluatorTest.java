
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

public class MoveRiskEvaluatorTest {

    private static final PlayerEntry RED =
            new PlayerEntry("Red", PlayerColor.RED);

    private static final PlayerEntry GREEN =
            new PlayerEntry("Green", PlayerColor.GREEN);

    private final MoveRiskEvaluator evaluator =
            new MoveRiskEvaluator();

    private GameState createGame() {

        return new GameState(
                List.of(RED, GREEN),
                new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });
    }

    @Test
    void identifiesCaptureWithoutMovingOpponent() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);
        Piece green = game.getPieces(GREEN).get(0);

        int target = java.util.stream.IntStream
                .rangeClosed(3, 10)
                .filter(i -> !game.isProtectedSquare(
                        game.getBoardCellAt(
                                RED.color(), i).orElseThrow()))
                .findFirst()
                .orElseThrow();

        game.placeAt(red, target - 3);

        var cell = game.getBoardCellAt(
                RED.color(), target).orElseThrow();

        int opponentProgress = game.getBoardTopology()
                .getPlayerPath(GREEN.color())
                .indexOf(cell);

        assertTrue(opponentProgress >= 0);

        game.placeAt(green, opponentProgress);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.capture());
        assertFalse(evaluation.protectedSquare());

        assertFalse(green.isInCastle());
        assertEquals(opponentProgress, green.getProgress());
        assertEquals(target - 3, red.getProgress());
        assertEquals(3, game.getPendingRoll());
        assertEquals(RED, game.getActivePlayer());

        game.movePiece(RED, red);

        assertTrue(green.isInCastle());
        assertFalse(evaluation.captureRisk());
    }

    @Test
    void protectedSquarePreventsCapture() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);
        Piece green = game.getPieces(GREEN).get(0);

        var cell = game.getBoardCellAt(
                GREEN.color(), 0).orElseThrow();

        int target = game.getBoardTopology()
                .getPlayerPath(RED.color())
                .indexOf(cell);

        assertTrue(target >= 3);

        game.placeAt(red, target - 3);
        game.placeAt(green, 0);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.protectedSquare());
        assertFalse(evaluation.capture());

        game.movePiece(RED, red);

        assertFalse(green.isInCastle());
    }

    @Test
    void identifiesCastleRelease() {

        GameState game = createGame();

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 6));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.castleRelease());
        assertTrue(evaluation.protectedSquare());
        assertFalse(evaluation.capture());
        assertFalse(evaluation.finish());
    }

    @Test
    void identifiesHomePathLanding() {

        GameState game = createGame();

        Piece piece = game.getPieces(RED).get(0);

        int entry = game.getEntrySteps(RED.color());

        game.placeAt(piece, entry - 1);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.homePath());
        assertFalse(evaluation.finish());
    }

    @Test
    void identifiesExactFinish() {

        GameState game = createGame();

        Piece piece = game.getPieces(RED).get(0);

        int finish = game.getFinishSteps(RED.color());

        game.placeAt(piece, finish - 3);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.finish());
        assertFalse(evaluation.capture());

        assertFalse(piece.isFinished());
        assertEquals(finish - 3, piece.getProgress());
    }

    @Test
    void rejectsStaleCandidate() {

        GameState game = createGame();

        Piece piece = game.getPieces(RED).get(0);

        game.placeAt(piece, 10);

        game.recordRoll(RED, 4);

        MoveCandidate candidate =
                game.getMoveCandidates().get(0);

        game.movePiece(RED, piece);

        assertThrows(IllegalArgumentException.class,
                () -> evaluator.evaluate(game, candidate));
    }
    @Test
    void identifiesCaptureRiskFromOpponent() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);
        Piece green = game.getPieces(GREEN).get(0);

        int target = java.util.stream.IntStream
                .rangeClosed(5, 10)
                .filter(i -> !game.isProtectedSquare(
                        game.getBoardCellAt(
                                RED.color(), i).orElseThrow()))
                .findFirst()
                .orElseThrow();

        var cell = game.getBoardCellAt(
                RED.color(), target).orElseThrow();

        int opponentTarget = game.getBoardTopology()
                .getPlayerPath(GREEN.color())
                .indexOf(cell);

        assertTrue(opponentTarget >= 3);

        game.placeAt(red, target - 3);
        game.placeAt(green, opponentTarget - 2);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.captureRisk());

        assertEquals(target - 3, red.getProgress());
        assertEquals(opponentTarget - 2, green.getProgress());
        assertEquals(3, game.getPendingRoll());
        assertEquals(RED, game.getActivePlayer());
    }
    @Test
    void protectedDestinationHasNoCaptureRisk() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);
        Piece green = game.getPieces(GREEN).get(0);

        var cell = game.getBoardCellAt(
                GREEN.color(), 0).orElseThrow();

        int target = game.getBoardTopology()
                .getPlayerPath(RED.color())
                .indexOf(cell);

        game.placeAt(red, target - 3);
        game.placeAt(green, 0);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.protectedSquare());
        assertFalse(evaluation.captureRisk());
    }
    @Test
    void formingDoubleBlockPreventsCaptureRisk() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);
        Piece teammate = game.getPieces(RED).get(1);
        Piece green = game.getPieces(GREEN).get(0);

        int target = java.util.stream.IntStream
                .rangeClosed(5, 10)
                .filter(i -> !game.isProtectedSquare(
                        game.getBoardCellAt(
                                RED.color(), i).orElseThrow()))
                .findFirst()
                .orElseThrow();

        var cell = game.getBoardCellAt(
                RED.color(), target).orElseThrow();

        int opponentTarget = game.getBoardTopology()
                .getPlayerPath(GREEN.color())
                .indexOf(cell);

        game.placeAt(red, target - 3);
        game.placeAt(teammate, target);
        game.placeAt(green, opponentTarget - 2);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        MoveCandidate candidate = game.getMoveCandidates()
                .stream()
                .filter(c -> c.piece() == red)
                .findFirst()
                .orElseThrow();

        var evaluation = evaluator.evaluate(game, candidate);

        assertFalse(evaluation.protectedSquare());
        assertFalse(evaluation.captureRisk());

        assertEquals(target - 3, red.getProgress());
        assertEquals(target, teammate.getProgress());
    }
    @Test
    void finishedDestinationHasNoCaptureRisk() {

        GameState game = createGame();

        Piece red = game.getPieces(RED).get(0);

        int finish = game.getFinishSteps(RED.color());

        game.placeAt(red, finish - 3);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(RED, 3));

        var evaluation = evaluator.evaluate(
                game, game.getMoveCandidates().get(0));

        assertTrue(evaluation.finish());
        assertFalse(evaluation.captureRisk());
        assertFalse(red.isFinished());
    }
}
