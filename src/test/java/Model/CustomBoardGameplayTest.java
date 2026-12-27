package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

class CustomBoardGameplayTest {

    private final List<PlayerEntry> players = List.of(
            new PlayerEntry("Nay", PlayerColor.RED),
            new PlayerEntry("Yara", PlayerColor.BLUE));

    private CustomBoardDefinition createBoard(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(42));

        return CustomBoardDefinition.create(
                "Custom Board", editor);
    }

    private void assertLayout(
            CustomBoardDefinition definition,
            GameState state) {

        GameBoardTopology expected =
                definition.createTopology();

        GameBoardTopology actual =
                state.getBoardTopology();

        assertEquals(
                definition.difficulty(),
                state.getDifficulty());

        assertEquals(
                expected.getBoardSize(),
                actual.getBoardSize());

        assertEquals(
                expected.getSafeSquares(),
                actual.getSafeSquares());

        assertEquals(
                expected.getQuestionSquares(),
                actual.getQuestionSquares());

        assertEquals(
                expected.getSurpriseSquares(),
                actual.getSurpriseSquares());
    }

    @Test
    void customEasyBoardPreservesLayout() {

        CustomBoardDefinition board =
                createBoard(GameDifficulty.EASY);

        GameState state = GameState.forCustomBoard(
                players, new Random(1), board);

        assertLayout(board, state);
    }

    @Test
    void customMediumBoardPreservesLayout() {

        CustomBoardDefinition board =
                createBoard(GameDifficulty.MEDIUM);

        GameState state = GameState.forCustomBoard(
                players, new Random(1), board);

        assertLayout(board, state);
    }

    @Test
    void customHardBoardPreservesLayout() {

        CustomBoardDefinition board =
                createBoard(GameDifficulty.HARD);

        GameState state = GameState.forCustomBoard(
                players, new Random(1), board);

        assertLayout(board, state);
    }

    @Test
    void customGameStartsWithFourPiecesPerPlayer() {

        GameState state = GameState.forCustomBoard(
                players,
                new Random(1),
                createBoard(GameDifficulty.MEDIUM));

        assertEquals(2, state.getPlayers().size());

        for (PlayerEntry player : players) {

            assertEquals(4, state.getPieces(player).size());

            assertTrue(state.getPieces(player)
                    .stream()
                    .allMatch(Piece::isInCastle));
        }

        assertTrue(state.isAwaitingRoll());
    }

    @Test
    void customSafeSquaresProvideProtection() {

        CustomBoardDefinition board =
                createBoard(GameDifficulty.HARD);

        GameState state = GameState.forCustomBoard(
                players, new Random(1), board);

        for (var cell : board.placement().safeSquares()) {

            assertTrue(state.isProtectedSquare(cell));
        }
    }

    @Test
    void customLayoutDoesNotDependOnTurnRandomness() {

        CustomBoardDefinition board =
                createBoard(GameDifficulty.HARD);

        GameState first = GameState.forCustomBoard(
                players, new Random(1), board);

        GameState second = GameState.forCustomBoard(
                players, new Random(999), board);

        assertLayout(board, first);
        assertLayout(board, second);
    }

    @Test
    void saveAndRestorePreserveCustomLayout() {

        for (GameDifficulty difficulty :
                GameDifficulty.values()) {

            CustomBoardDefinition board =
                    createBoard(difficulty);

            GameState original = GameState.forCustomBoard(
                    players, new Random(1), board);

            GameSnapshot snapshot =
                    original.createSnapshot();

            GameState restored =
                    GameState.restore(snapshot);

            assertLayout(board, restored);
        }
    }

    @Test
    void missingCustomBoardIsRejected() {

        assertThrows(IllegalArgumentException.class,
                () -> GameState.forCustomBoard(
                        players, new Random(1), null));
    }
}