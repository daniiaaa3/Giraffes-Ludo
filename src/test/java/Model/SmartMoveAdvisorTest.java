
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

public class SmartMoveAdvisorTest {

    private final SmartMoveAdvisor advisor =
            new SmartMoveAdvisor();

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
    void noRecommendationBeforeRoll() {

        GameState game = createGame();

        assertTrue(advisor.recommend(game).isEmpty());
    }

    @Test
    void recommendsLegalCastleRelease() {

        GameState game = createGame();

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(
                        game.getActivePlayer(), 6));

        MoveRecommendation recommendation =
                advisor.recommend(game).orElseThrow();

        assertTrue(game.getMoveCandidates()
                .contains(recommendation.candidate()));

        assertTrue(recommendation.evaluation()
                .castleRelease());

        assertEquals(0,
                recommendation.candidate().toProgress());

        assertTrue(recommendation.piece().isInCastle());
    }

    @Test
    void prefersFinishOverRegularMovement() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece regular = game.getPieces(player).get(0);
        Piece nearFinish = game.getPieces(player).get(1);

        int finish = game.getFinishSteps(player.color());

        game.placeAt(regular, 10);
        game.placeAt(nearFinish, finish - 3);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordRoll(player, 3));

        MoveRecommendation recommendation =
                advisor.recommend(game).orElseThrow();

        assertSame(nearFinish, recommendation.piece());

        assertTrue(recommendation.evaluation().finish());

        assertTrue(recommendation.explanation()
                .contains("Reach the finish"));
    }

    @Test
    void resolvesEqualScoresDeterministically() {

        GameState game = createGame();

        game.recordRoll(game.getActivePlayer(), 6);

        MoveRecommendation first =
                advisor.recommend(game).orElseThrow();

        MoveRecommendation second =
                advisor.recommend(game).orElseThrow();

        assertEquals(0, first.piece().getId());
        assertEquals(first, second);
    }

    @Test
    void supportsAlternativeScoringStrategy() {

        GameState game = createGame();

        game.recordRoll(game.getActivePlayer(), 6);

        MoveScoringStrategy customStrategy =
                (candidate, evaluation) ->
                        candidate.piece().getId();

        SmartMoveAdvisor customAdvisor =
                new SmartMoveAdvisor(customStrategy);

        MoveRecommendation recommendation =
                customAdvisor.recommend(game).orElseThrow();

        assertEquals(3, recommendation.piece().getId());
        assertEquals(3, recommendation.score());
    }

    @Test
    void recommendsEvenWhenAllScoresAreNegative() {

        GameState game = createGame();

        game.recordRoll(game.getActivePlayer(), 6);

        SmartMoveAdvisor customAdvisor =
                new SmartMoveAdvisor(
                        (candidate, evaluation) -> -50);

        MoveRecommendation recommendation =
                customAdvisor.recommend(game).orElseThrow();

        assertEquals(-50, recommendation.score());
        assertEquals(0, recommendation.piece().getId());
    }

    @Test
    void recommendationDoesNotModifyGameState() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        game.recordRoll(player, 4);

        List<MoveCandidate> before =
                game.getMoveCandidates();

        advisor.recommend(game).orElseThrow();

        assertEquals(before, game.getMoveCandidates());
        assertEquals(10, piece.getProgress());
        assertEquals(4, game.getPendingRoll());
        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertTrue(game.getLastMoveResult().isEmpty());
    }

    @Test
    void noRecommendationAfterMoveIsCompleted() {

        GameState game = createGame();
        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);

        game.placeAt(piece, 10);

        game.recordRoll(player, 4);
        game.movePiece(player, piece);

        assertTrue(advisor.recommend(game).isEmpty());
    }
}
