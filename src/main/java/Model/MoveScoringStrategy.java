
package Model;

import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Strategy for scoring legal move candidates.
 *
 * Design Pattern: Strategy
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public interface MoveScoringStrategy {

    int score(
            MoveCandidate candidate,
            LandingEvaluation evaluation);
}
