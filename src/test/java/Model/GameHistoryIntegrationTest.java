package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistorySaveController;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.Piece.State;
import Model.TurnRollRules.Outcome;

/**
 * Integration tests for automatic game history saving.
 *
 * SRS Requirements: FR-9.1, FR-9.5, FR-9.6, FR-9.7
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
public class GameHistoryIntegrationTest {

    private static final PlayerEntry A =
            new PlayerEntry("Yara", PlayerColor.RED);

    private static final PlayerEntry B =
            new PlayerEntry("Nay", PlayerColor.BLUE);

    private static final PlayerEntry C =
            new PlayerEntry("Marwa", PlayerColor.GREEN);

    private static final PlayerEntry D =
            new PlayerEntry("Dania", PlayerColor.YELLOW);

    private static final List<PlayerEntry> PLAYERS =
            List.of(A, B, C, D);

    @TempDir
    Path tempDir;

    private Path historyFile;

    private GameHistoryRepository repository;

    private List<RuntimeException> failures;

    @BeforeEach
    void setUp() {

        historyFile = tempDir.resolve("game-history.csv");

        repository = new GameHistoryRepository(historyFile);

        failures = new ArrayList<>();
    }

    private GameState createGame(int playerCount) {

        Random random = new Random() {

            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };

        GameState state = new GameState(
                PLAYERS.subList(0, playerCount),
                random);

        GameHistorySaveController.register(
                state,
                repository,
                failures::add);

        return state;
    }

    /**
     * Places three pieces at the finish and prepares
     * the fourth piece for its final movement.
     */
    private Piece prepareFinalPiece(
            GameState state,
            PlayerEntry player) {

        int finish = state.getFinishSteps(
                player.color());

        List<Piece> pieces = state.getPieces(player);

        for (int i = 0; i < 3; i++) {

            pieces.get(i).moveTo(
                    finish,
                    State.FINISHED);
        }

        Piece lastPiece = pieces.get(3);

        lastPiece.moveTo(
                finish - 2,
                State.HOME_PATH);

        return lastPiece;
    }

    private void finishPlayer(
            GameState state,
            PlayerEntry player) {

        Piece lastPiece = prepareFinalPiece(
                state, player);

        state.sendToFinish(lastPiece);
    }

    // GHI-01
    @Test
    void completedGameIsAutomaticallySaved()
            throws Exception {

        GameState state = createGame(2);

        Piece lastPiece = prepareFinalPiece(state, A);

        assertEquals(
                Outcome.MOVE_REQUIRED,
                state.recordRoll(A, 2));

        state.movePiece(A, lastPiece);

        assertTrue(state.isGameOver());

        assertTrue(Files.exists(historyFile));

        List<GameHistoryRecord> records =
                repository.loadAll();

        assertEquals(1, records.size());

        GameHistoryRecord record = records.get(0);

        assertEquals(1L, record.gameId());

        assertEquals(GameDifficulty.EASY,
                record.difficulty());

        assertEquals(
                List.of("Yara", "Nay"),
                record.ranking());

        assertTrue(failures.isEmpty());
    }

    // GHI-02
    @Test
    void unfinishedGameIsNotSaved()
            throws Exception {

        GameState state = createGame(2);

        state.recordRoll(state.getActivePlayer(), 3);

        assertFalse(state.isGameOver());

        assertFalse(Files.exists(historyFile));

        assertTrue(repository.loadAll().isEmpty());

        assertTrue(failures.isEmpty());
    }

    // GHI-03
    @Test
    void historyIsSavedOnlyAfterFinalRanking()
            throws Exception {

        GameState state = createGame(3);

        finishPlayer(state, A);

        assertFalse(state.isGameOver());

        assertTrue(repository.loadAll().isEmpty());

        finishPlayer(state, B);

        assertTrue(state.isGameOver());

        List<GameHistoryRecord> records =
                repository.loadAll();

        assertEquals(1, records.size());

        assertEquals(
                List.of("Yara", "Nay", "Marwa"),
                records.get(0).ranking());

        assertEquals("",
                records.get(0).playerNameAt(4));
    }

    // GHI-04
    @Test
    void multipleCompletedGamesAreAppended()
            throws Exception {

        GameState firstGame = createGame(2);

        finishPlayer(firstGame, A);

        String originalContent =
                Files.readString(historyFile);

        GameState secondGame = createGame(4);

        finishPlayer(secondGame, B);
        finishPlayer(secondGame, C);
        finishPlayer(secondGame, D);

        assertTrue(secondGame.isGameOver());

        List<GameHistoryRecord> records =
                repository.loadAll();

        assertEquals(2, records.size());

        assertEquals(1L, records.get(0).gameId());

        assertEquals(2L, records.get(1).gameId());

        assertEquals(
                List.of("Nay", "Marwa", "Dania", "Yara"),
                records.get(1).ranking());

        assertTrue(
                Files.readString(historyFile)
                        .startsWith(originalContent));
    }

    // GHI-05
    @Test
    void completedGameIsNotSavedTwice()
            throws Exception {

        GameState state = createGame(2);

        Piece lastPiece = prepareFinalPiece(state, A);

        state.sendToFinish(lastPiece);

        assertTrue(state.isGameOver());

        assertThrows(
                IllegalArgumentException.class,
                () -> state.sendToFinish(lastPiece));

        assertEquals(1, repository.loadAll().size());

        assertTrue(failures.isEmpty());
    }

    // GHI-06
    @Test
    void saveFailureDoesNotPreventGameCompletion()
            throws Exception {

        String invalidContent = "invalid,header";

        Files.writeString(
                historyFile,
                invalidContent);

        GameState state = createGame(2);

        assertDoesNotThrow(
                () -> finishPlayer(state, A));

        assertTrue(state.isGameOver());

        assertTrue(state.getResult().isPresent());

        assertEquals(1, failures.size());

        assertInstanceOf(
                UncheckedIOException.class,
                failures.get(0));

        assertEquals(
                1,
                state.getGameOverListenerErrors().size());

        assertEquals(
                invalidContent,
                Files.readString(historyFile));
    }
}