
package Model;

import java.util.Objects;

import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Represents the recommendation returned by the advisor.
 *
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public record MoveRecommendation(
        MoveCandidate candidate,
        LandingEvaluation evaluation,
        int score,
        String explanation) {

    public MoveRecommendation {

        Objects.requireNonNull(candidate);
        Objects.requireNonNull(evaluation);
        Objects.requireNonNull(explanation);
    }

    public Piece piece() {
        return candidate.piece();
    }
}
