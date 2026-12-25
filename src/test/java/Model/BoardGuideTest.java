package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.BoardGuide.Kind;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

public class BoardGuideTest {

    private GameState createGame(GameDifficulty difficulty) {

        return GameState.forDifficulty(
                List.of(
                        new PlayerEntry("Red", PlayerColor.RED),
                        new PlayerEntry("Blue", PlayerColor.BLUE)),
                new Random(42),
                difficulty);
    }

    @Test
    void describesSafeSquaresAcrossAllLevels() {

        for (GameDifficulty difficulty : GameDifficulty.values()) {

            GameState game = createGame(difficulty);

            var squares =
                    game.getBoardTopology().getSafeSquares();

            assertFalse(squares.isEmpty());

            for (BoardCell cell : squares) {

                var info =
                        BoardGuide.describe(game, cell).orElseThrow();

                assertEquals(Kind.SAFE, info.kind());
                assertEquals("Safe Square", info.title());
            }
        }
    }

    @Test
    void describesQuestionSquares() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            GameState game = createGame(difficulty);

            var questions =
                    game.getBoardTopology().getQuestionSquares();

            assertFalse(questions.isEmpty());

            questions.forEach((cell, level) -> {

                var info =
                        BoardGuide.describe(game, cell).orElseThrow();

                assertEquals(Kind.QUESTION, info.kind());

                assertTrue(
                        info.title().contains(level.name()));

                int steps = QuestionEffect.calculateSteps(
                        QuestionDifficulty.valueOf(level.name()),
                        true);

                assertTrue(
                        info.description().contains("+" + steps));

                assertTrue(
                        info.description().contains("-" + steps));
            });
        }
    }

    @Test
    void describesSurpriseSquares() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            GameState game = createGame(difficulty);

            var surprises =
                    game.getBoardTopology().getSurpriseSquares();

            assertFalse(surprises.isEmpty());

            for (BoardCell cell : surprises) {

                var info =
                        BoardGuide.describe(game, cell).orElseThrow();

                assertEquals(Kind.SURPRISE, info.kind());
            }
        }
    }

    @Test
    void describesCastleHomePathAndFinish() {

        for (GameDifficulty difficulty : GameDifficulty.values()) {

            GameState game = createGame(difficulty);

            var topology = game.getBoardTopology();

            int inset = (topology.getBoardSize() - 15) / 2;

            BoardCell castle =
                    new BoardCell(inset + 2, inset + 2);

            assertEquals(Kind.CASTLE,
                    BoardGuide.describe(game, castle)
                            .orElseThrow().kind());

            var path = topology.getPlayerPath(PlayerColor.RED);

            assertEquals(Kind.START,
                    BoardGuide.describe(game, path.get(0))
                            .orElseThrow().kind());

            int homeIndex =
                    topology.getEntrySteps(PlayerColor.RED) + 1;

            assertEquals(Kind.HOME_PATH,
                    BoardGuide.describe(game, path.get(homeIndex))
                            .orElseThrow().kind());

            assertEquals(Kind.FINISH,
                    BoardGuide.describe(
                            game, path.get(path.size() - 1))
                            .orElseThrow().kind());
        }
    }

    @Test
    void detectsDoubleBlockFromCurrentGameState() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();

        Piece first = game.getPieces(player).get(0);
        Piece second = game.getPieces(player).get(1);

        game.placeAt(first, 10);
        game.placeAt(second, 10);

        BoardCell cell =
                game.getBoardCell(first).orElseThrow();

        assertEquals(Kind.DOUBLE_BLOCK,
                BoardGuide.describe(game, cell)
                        .orElseThrow().kind());

        game.placeAt(second, 11);

        assertNotEquals(
                Kind.DOUBLE_BLOCK,
                BoardGuide.describe(game, cell)
                        .map(BoardGuide.GuideInfo::kind)
                        .orElse(null));
    }

    @Test
    void ignoresOrdinaryAndInvalidCells() {

        GameState game = createGame(GameDifficulty.EASY);

        var topology = game.getBoardTopology();

        BoardCell ordinary = topology
                .getPlayerPath(PlayerColor.RED)
                .subList(1, topology.getEntrySteps(PlayerColor.RED))
                .stream()
                .filter(cell -> !game.isProtectedSquare(cell))
                .findFirst()
                .orElseThrow();

        assertTrue(
                BoardGuide.describe(game, ordinary).isEmpty());

        assertTrue(
                BoardGuide.describe(game, null).isEmpty());

        assertTrue(
                BoardGuide.describe(
                        game, new BoardCell(-1, 0)).isEmpty());

        assertTrue(
                BoardGuide.describe(
                        game, new BoardCell(100, 100)).isEmpty());
    }

    @Test
    void guideDoesNotModifyGameState() {

        GameState game = createGame(GameDifficulty.EASY);

        PlayerEntry player = game.getActivePlayer();

        game.recordRoll(player, 6);

        var before = game.getMoveCandidates();

        for (BoardCell cell :
                game.getBoardTopology().getSafeSquares()) {

            BoardGuide.describe(game, cell);
        }

        assertEquals(before, game.getMoveCandidates());
        assertEquals(6, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());

        assertTrue(game.getPieces(player).stream()
                .allMatch(Piece::isInCastle));
    }
}