
package Model;

import java.util.Objects;

import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Balances progress, opportunities and capture risk.
 *
 * Design Pattern: Strategy - Concrete Strategy
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public final class BalancedMoveScoringStrategy
        implements MoveScoringStrategy {

    private static final int FINISH_BONUS = 100;
    private static final int CAPTURE_BONUS = 35;
    private static final int HOME_PATH_BONUS = 20;
    private static final int PROTECTED_BONUS = 15;
    private static final int CASTLE_RELEASE_BONUS = 10;

    private static final int SURPRISE_PENALTY = 10;
    private static final int CAPTURE_RISK_PENALTY = 40;

    private static final int MAX_PROGRESS_SCORE = 30;

    @Override
    public int score(
            MoveCandidate candidate,
            LandingEvaluation evaluation) {

        Objects.requireNonNull(candidate);
        Objects.requireNonNull(evaluation);

        int score = candidate.isCastleRelease()
                ? 0
                : Math.min(
                        candidate.movementDistance(),
                        MAX_PROGRESS_SCORE);

        if (evaluation.finish()) {
            score += FINISH_BONUS;
        }

        if (evaluation.capture()) {
            score += CAPTURE_BONUS;
        }

        if (evaluation.homePath()) {
            score += HOME_PATH_BONUS;
        }

        if (evaluation.protectedSquare()) {
            score += PROTECTED_BONUS;
        }

        if (evaluation.castleRelease()) {
            score += CASTLE_RELEASE_BONUS;
        }

        if (evaluation.surpriseSquare()) {
            score -= SURPRISE_PENALTY;
        }

        if (evaluation.captureRisk()) {
            score -= CAPTURE_RISK_PENALTY;
        }

        return score;
    }
}
