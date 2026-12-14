
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

public class AdvancedSmartMoveAdvisorTest {

    private static final PlayerEntry RED =
            new PlayerEntry("Red", PlayerColor.RED);

    private static final PlayerEntry GREEN =
            new PlayerEntry("Green", PlayerColor.GREEN);

    private final SmartMoveAdvisor advisor =
            new SmartMoveAdvisor();

    private GameState createGame(GameDifficulty difficulty) {

        return GameState.forDifficulty(
                List.of(RED, GREEN),
                new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                },
                difficulty);
    }

    @Test
    void detectsCaptureRiskWithMediumBoost() {

        verifyAdvancedCaptureRisk(
                GameDifficulty.MEDIUM, 4, 3);
    }

    @Test
    void detectsCaptureRiskWithHardUltraBoost() {

        verifyAdvancedCaptureRisk(
                GameDifficulty.HARD, 5, 6);
    }

    private void verifyAdvancedCaptureRisk(
            GameDifficulty difficulty,
            int opponentSteps,
            int opponentSpecial) {

        GameState game = createGame(difficulty);

        Piece red = game.getPieces(RED).get(0);
        Piece green = game.getPieces(GREEN).get(0);

        int distance = AdvancedDiceMovementCalculator
                .calculateTrackSteps(
                        difficulty,
                        opponentSteps,
                        opponentSpecial);

        var redPath = game.getBoardTopology()
                .getPlayerPath(RED.color());

        var greenPath = game.getBoardTopology()
                .getPlayerPath(GREEN.color());

        int target = java.util.stream.IntStream
                .rangeClosed(3,
                        game.getEntrySteps(RED.color()))
                .filter(i -> !game.isProtectedSquare(
                        redPath.get(i)))
                .filter(i -> {
                    int opponentTarget =
                            greenPath.indexOf(redPath.get(i));

                    return opponentTarget >= distance
                            && opponentTarget <=
                               game.getEntrySteps(GREEN.color());
                })
                .findFirst()
                .orElseThrow();

        int opponentTarget =
                greenPath.indexOf(redPath.get(target));

        game.placeAt(red, target - 3);
        game.placeAt(green, opponentTarget - distance);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(RED, 3, 2));

        MoveRecommendation recommendation =
                advisor.recommend(game).orElseThrow();

        assertSame(red, recommendation.piece());
        assertEquals(target,
                recommendation.candidate().toProgress());

        assertTrue(recommendation.evaluation()
                .captureRisk());

        assertEquals(target - 3, red.getProgress());

        assertEquals(opponentTarget - distance,
                green.getProgress());

        assertEquals(3, game.getPendingRoll());
        assertEquals(2, game.getPendingSpecialDie());

        // Verify that the predicted threat is real.
        game.movePiece(RED, red);

        assertEquals(GREEN, game.getActivePlayer());

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(
                        GREEN, opponentSteps, opponentSpecial));

        game.movePiece(GREEN, green);

        assertTrue(red.isInCastle());
    }

    @Test
    void identifiesQuestionSquaresInAdvancedLevels() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            verifySpecialSquare(difficulty, true);
        }
    }

    @Test
    void identifiesSurpriseSquaresInAdvancedLevels() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            verifySpecialSquare(difficulty, false);
        }
    }

    private void verifySpecialSquare(
            GameDifficulty difficulty,
            boolean question) {

        GameState game = createGame(difficulty);

        Piece piece = game.getPieces(RED).get(0);

        GameBoardTopology topology =
                game.getBoardTopology();

        var path = topology.getPlayerPath(RED.color());

        int target = java.util.stream.IntStream
                .rangeClosed(1,
                        game.getEntrySteps(RED.color()))
                .filter(i -> question
                        ? topology.getQuestionSquares()
                                  .containsKey(path.get(i))
                        : topology.getSurpriseSquares()
                                  .contains(path.get(i)))
                .findFirst()
                .orElseThrow();

        game.placeAt(piece, target - 1);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(RED, 1, 2));

        MoveRecommendation recommendation =
                advisor.recommend(game).orElseThrow();

        assertEquals(target,
                recommendation.candidate().toProgress());

        assertEquals(question,
                recommendation.evaluation().questionSquare());

        assertEquals(!question,
                recommendation.evaluation().surpriseSquare());

        assertEquals(target - 1, piece.getProgress());
    }

    @Test
    void noRecommendationForZeroDistanceRoll() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            GameState game = createGame(difficulty);

            Piece piece = game.getPieces(RED).get(0);

            game.placeAt(piece, 10);

            game.recordAdvancedRoll(RED, 4, 1);

            assertTrue(game.getMoveCandidates().isEmpty());
            assertTrue(advisor.recommend(game).isEmpty());

            assertEquals(10, piece.getProgress());
        }
    }

    @Test
    void supportsSurpriseUltraBoostInMedium() {

        GameState game = createGame(GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(RED).get(0);

        game.placeAt(piece, 10);

        assertEquals(Outcome.MOVE_REQUIRED,
                game.recordUltraBoostSurpriseRoll(
                        RED, 4, 6));

        MoveRecommendation recommendation =
                advisor.recommend(game).orElseThrow();

        assertSame(piece, recommendation.piece());

        assertEquals(30,
                recommendation.candidate().toProgress());

        assertEquals(10, piece.getProgress());

        assertEquals(4, game.getPendingRoll());
        assertEquals(6, game.getPendingSpecialDie());
    }
}
