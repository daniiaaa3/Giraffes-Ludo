
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

public class MoveCandidateTest {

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
    void noCandidatesBeforeRoll() {

        GameState game = createGame();

        assertTrue(game.getMoveCandidates().isEmpty());
    }

    @Test
    void createsCandidatesForCastleRelease() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 6));

        List<MoveCandidate> candidates =
                game.getMoveCandidates();

        assertEquals(4, candidates.size());

        for (MoveCandidate candidate : candidates) {

            assertTrue(candidate.isCastleRelease());
            assertEquals(-1, candidate.fromProgress());
            assertEquals(0, candidate.toProgress());
            assertTrue(candidate.piece().isInCastle());
        }

        assertEquals(6, game.getPendingRoll());
    }

    @Test
    void createsOnlyLegalMoveCandidates() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece first = game.getPieces(player).get(0);
        Piece second = game.getPieces(player).get(1);

        game.placeAt(first, 10);
        game.placeAt(second, 20);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 4));

        List<MoveCandidate> candidates =
                game.getMoveCandidates();

        assertEquals(2, candidates.size());

        assertEquals(new MoveCandidate(first, 10, 14),
                candidates.get(0));

        assertEquals(new MoveCandidate(second, 20, 24),
                candidates.get(1));

        assertEquals(4,
                candidates.get(0).movementDistance());
    }

    @Test
    void candidatesDoNotModifyGameState() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);
        game.recordRoll(player, 4);

        List<MoveCandidate> candidates =
                game.getMoveCandidates();

        assertEquals(1, candidates.size());
        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertTrue(game.getLastMoveResult().isEmpty());
    }

    @Test
    void candidateListIsUnmodifiable() {

        GameState game = createGame();

        game.recordRoll(game.getActivePlayer(), 6);

        List<MoveCandidate> candidates =
                game.getMoveCandidates();

        assertThrows(UnsupportedOperationException.class,
                () -> candidates.clear());
    }

    @Test
    void rejectsInvalidCandidate() {

        GameState game = createGame();

        Piece piece = game.getPieces(
                game.getActivePlayer()).get(0);

        assertThrows(IllegalArgumentException.class,
                () -> new MoveCandidate(null, 0, 4));

        assertThrows(IllegalArgumentException.class,
                () -> new MoveCandidate(piece, 10, 5));

        assertThrows(IllegalArgumentException.class,
                () -> new MoveCandidate(piece, 10, 10));
    }
}
