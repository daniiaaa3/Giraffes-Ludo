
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
    private GameState createGame(GameDifficulty difficulty) {

        return GameState.forDifficulty(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Blue", PlayerColor.BLUE)
                ),
                new Random(42),
                difficulty);
    }
    @Test
    void previewSupportsMediumBoost() {

        GameState game = createGame(GameDifficulty.MEDIUM);
        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(player, 4, 3));

        assertEquals(OptionalInt.of(18),
                game.previewMoveDestination(piece));

        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(3, game.getPendingSpecialDie());

        game.movePiece(player, piece);

        assertEquals(18, piece.getProgress());
    }
    @Test
    void previewSupportsHardUltraBoost() {

        GameState game = createGame(GameDifficulty.HARD);
        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(player, 4, 6));

        assertEquals(OptionalInt.of(30),
                game.previewMoveDestination(piece));

        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(6, game.getPendingSpecialDie());

        game.movePiece(player, piece);

        assertEquals(30, piece.getProgress());
    }
    @Test
    void previewHomePathIgnoresSpecialDie() {

        GameState game = createGame(GameDifficulty.HARD);
        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        int start = game.getEntrySteps(player.color()) + 1;

        game.placeAt(piece, start);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(player, 3, 6));

        assertEquals(OptionalInt.of(start + 3),
                game.previewMoveDestination(piece));

        assertEquals(start, piece.getProgress());

        game.movePiece(player, piece);

        assertEquals(start + 3, piece.getProgress());
    }
    @Test
    void previewStopsBeforeOpponentDoubleBlock() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        PlayerColor opponentColor =
                player.color() == PlayerColor.RED
                ? PlayerColor.BLUE
                : PlayerColor.RED;

        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 0);

        var blockCell = game.getBoardCellAt(
                player.color(), 3).orElseThrow();

        int opponentProgress = game.getBoardTopology()
                .getPlayerPath(opponentColor)
                .indexOf(blockCell);

        assertTrue(opponentProgress >= 0);

        List<Piece> opponents = game.getPieces(opponentColor);

        game.placeAt(opponents.get(0), opponentProgress);
        game.placeAt(opponents.get(1), opponentProgress);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 5));

        assertEquals(OptionalInt.of(2),
                game.previewMoveDestination(piece));

        assertEquals(0, piece.getProgress());

        game.movePiece(player, piece);

        assertEquals(2, piece.getProgress());
    }
    @Test
    void previewSupportsSurpriseUltraBoostInMedium() {

        GameState game = createGame(GameDifficulty.MEDIUM);
        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordUltraBoostSurpriseRoll(
                        player, 4, 6));

        assertEquals(OptionalInt.of(30),
                game.previewMoveDestination(piece));

        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(6, game.getPendingSpecialDie());
        assertEquals(player, game.getActivePlayer());

        game.movePiece(player, piece);

        assertEquals(30, piece.getProgress());
    }
    @Test
    void previewRejectsNonSelectablePieces() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece movable = game.getPieces(player).get(0);
        Piece castlePiece = game.getPieces(player).get(1);

        PlayerColor opponentColor =
                player.color() == PlayerColor.RED
                ? PlayerColor.BLUE
                : PlayerColor.RED;

        Piece opponent = game.getPieces(opponentColor).get(0);

        game.placeAt(movable, 10);
        game.placeAt(opponent, 5);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 4));

        assertEquals(OptionalInt.empty(),
                game.previewMoveDestination(castlePiece));

        assertEquals(OptionalInt.empty(),
                game.previewMoveDestination(opponent));

        assertEquals(OptionalInt.empty(),
                game.previewMoveDestination(null));

        assertEquals(OptionalInt.of(14),
                game.previewMoveDestination(movable));
    }
}
