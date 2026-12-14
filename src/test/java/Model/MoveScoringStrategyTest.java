
package Model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.MoveRiskEvaluator.LandingEvaluation;

public class MoveScoringStrategyTest {

    private final MoveScoringStrategy strategy =
            new BalancedMoveScoringStrategy();

    private final Piece piece =
            new Piece(PlayerColor.RED, 0);

    private final MoveCandidate candidate =
            new MoveCandidate(piece, 10, 14);

    @Test
    void rewardsForwardProgress() {

        var evaluation = new LandingEvaluation(
                false, false, false, false,
                false, false, false, false);

        assertEquals(4,
                strategy.score(candidate, evaluation));
    }

    @Test
    void rewardsCapture() {

        var evaluation = new LandingEvaluation(
                true, false, false, false,
                false, false, false, false);

        assertEquals(39,
                strategy.score(candidate, evaluation));
    }

    @Test
    void rewardsProtectedSquare() {

        var evaluation = new LandingEvaluation(
                false, true, false, false,
                false, false, false, false);

        assertEquals(19,
                strategy.score(candidate, evaluation));
    }

    @Test
    void penalizesCaptureRisk() {

        var evaluation = new LandingEvaluation(
                false, false, false, false,
                false, false, false, true);

        assertEquals(-36,
                strategy.score(candidate, evaluation));
    }

    @Test
    void finishHasHigherPriorityThanCapture() {

        var finish = new LandingEvaluation(
                false, true, true, false,
                false, false, false, false);

        var capture = new LandingEvaluation(
                true, false, false, false,
                false, false, false, false);

        assertTrue(
                strategy.score(candidate, finish)
                > strategy.score(candidate, capture));
    }

    @Test
    void rewardsHomePath() {

        var evaluation = new LandingEvaluation(
                false, false, false, true,
                false, false, false, false);

        assertEquals(24,
                strategy.score(candidate, evaluation));
    }

    @Test
    void rewardsCastleReleaseWithoutCountingDistance() {

        MoveCandidate release =
                new MoveCandidate(piece, -1, 0);

        var evaluation = new LandingEvaluation(
                false, true, false, false,
                true, false, false, false);

        assertEquals(25,
                strategy.score(release, evaluation));
    }

    @Test
    void penalizesUncertainSurpriseLanding() {

        var evaluation = new LandingEvaluation(
                false, false, false, false,
                false, false, true, false);

        assertEquals(-6,
                strategy.score(candidate, evaluation));
    }

    @Test
    void questionSquareIsNeutral() {

        var evaluation = new LandingEvaluation(
                false, false, false, false,
                false, true, false, false);

        assertEquals(4,
                strategy.score(candidate, evaluation));
    }

    @Test
    void combinesCaptureRewardAndRiskPenalty() {

        var evaluation = new LandingEvaluation(
                true, false, false, false,
                false, false, false, true);

        assertEquals(-1,
                strategy.score(candidate, evaluation));
    }
}
