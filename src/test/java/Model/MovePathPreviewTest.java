package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

public class MovePathPreviewTest {

    private GameState createGame(
            GameDifficulty difficulty) {

        return GameState.forDifficulty(
                List.of(
                        new PlayerEntry("Red", PlayerColor.RED),
                        new PlayerEntry("Blue", PlayerColor.BLUE)),
                new Random(42),
                difficulty);
    }

    @Test
    void noPreviewBeforeRolling() {

        GameState game = createGame(GameDifficulty.EASY);

        Piece piece =
                game.getPieces(game.getActivePlayer()).get(0);

        assertTrue(
                MovePathPreview.forPiece(game, piece).isEmpty());
    }

    @Test
    void previewsCastleRelease() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.recordRoll(player, 6);

        MovePathPreview preview =
                MovePathPreview.forPiece(game, piece).orElseThrow();

        assertEquals(1, preview.steps());
        assertTrue(preview.candidate().isCastleRelease());

        assertEquals(
                game.getBoardCellAt(player.color(), 0).orElseThrow(),
                preview.destination());

        assertTrue(piece.isInCastle());
    }

    @Test
    void previewsEntireForwardPath() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);
        game.recordRoll(player, 4);

        MovePathPreview preview =
                MovePathPreview.forPiece(game, piece).orElseThrow();

        assertEquals(4, preview.steps());

        for (int i = 0; i < 4; i++) {

            assertEquals(
                    game.getBoardCellAt(
                            player.color(), 11 + i).orElseThrow(),
                    preview.cells().get(i));
        }

        assertEquals(14, preview.candidate().toProgress());
    }

    @Test
    void previewDoesNotModifyGameState() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);
        game.recordRoll(player, 4);

        MovePathPreview.forPiece(game, piece).orElseThrow();

        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertTrue(game.getLastMoveResult().isEmpty());
    }

    @Test
    void previewsMediumBoostPath() {

        GameState game = createGame(GameDifficulty.MEDIUM);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);
        game.recordAdvancedRoll(player, 4, 3);

        MovePathPreview preview =
                MovePathPreview.forPiece(game, piece).orElseThrow();

        assertEquals(8, preview.steps());
        assertEquals(18, preview.candidate().toProgress());
        assertEquals(10, piece.getProgress());
    }

    @Test
    void previewsHardUltraBoostPath() {

        GameState game = createGame(GameDifficulty.HARD);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);
        game.recordAdvancedRoll(player, 4, 6);

        MovePathPreview preview =
                MovePathPreview.forPiece(game, piece).orElseThrow();

        assertEquals(20, preview.steps());
        assertEquals(30, preview.candidate().toProgress());
        assertEquals(10, piece.getProgress());
    }

    @Test
    void rejectsNonSelectablePiece() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();

        Piece movable = game.getPieces(player).get(0);
        Piece castlePiece = game.getPieces(player).get(1);

        game.placeAt(movable, 10);
        game.recordRoll(player, 4);

        assertTrue(
                MovePathPreview.forPiece(
                        game, castlePiece).isEmpty());

        assertTrue(
                MovePathPreview.forPiece(
                        game, null).isEmpty());

        assertTrue(
                MovePathPreview.forPiece(
                        game, movable).isPresent());
    }

    @Test
    void previewPathIsImmutable() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();
        Piece piece = game.getPieces(player).get(0);

        game.recordRoll(player, 6);

        MovePathPreview preview =
                MovePathPreview.forPiece(game, piece).orElseThrow();

        assertThrows(
                UnsupportedOperationException.class,
                () -> preview.cells().clear());
    }
}