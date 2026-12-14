
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

/**
 * Unit tests for Smart Move Advisor move preview.
 * Iteration 3 - Bonus Feature.
 */
public class MovePreviewTest {

    private GameState createGame() {

        return GameState.forDifficulty(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Blue", PlayerColor.BLUE)
                ),
                new Random(42),
                GameDifficulty.EASY);
    }

    @Test
    void previewWithoutPendingRollReturnsEmpty() {

        GameState game = createGame();

        Piece piece = game.getPieces(
                game.getActivePlayer()).get(0);

        assertEquals(
                OptionalInt.empty(),
                game.previewMoveDestination(piece));
    }

    @Test
    void previewCastleReleaseDoesNotMovePiece() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 6));

        assertEquals(OptionalInt.of(0),
                game.previewMoveDestination(piece));

        assertTrue(piece.isInCastle());
        assertEquals(Piece.CASTLE_PROGRESS,
                piece.getProgress());

        assertEquals(6, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertTrue(game.getLastMoveResult().isEmpty());
    }

    @Test
    void previewMatchesActualForwardMove() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 4));

        assertEquals(OptionalInt.of(14),
                game.previewMoveDestination(piece));

        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertTrue(game.getLastMoveResult().isEmpty());

        game.movePiece(player, piece);

        assertEquals(14, piece.getProgress());
    }
}
