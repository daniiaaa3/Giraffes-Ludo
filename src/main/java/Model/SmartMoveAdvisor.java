
package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Recommends the highest-scoring legal move.
 *
 * Design Pattern: Strategy - Context
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public final class SmartMoveAdvisor {

    private final MoveRiskEvaluator evaluator;
    private final MoveScoringStrategy strategy;

    public SmartMoveAdvisor() {

        this(new BalancedMoveScoringStrategy());
    }

    public SmartMoveAdvisor(
            MoveScoringStrategy strategy) {

        this.strategy = Objects.requireNonNull(strategy);
        this.evaluator = new MoveRiskEvaluator();
    }

    /**
     * Returns the recommended move without executing it.
     */
    public Optional<MoveRecommendation> recommend(
            GameState game) {

        Objects.requireNonNull(game);

        if (!game.isAwaitingMove() || game.isGameOver()) {
            return Optional.empty();
        }

        MoveRecommendation best = null;

        for (MoveCandidate candidate
                : game.getMoveCandidates()) {

            LandingEvaluation evaluation =
                    evaluator.evaluate(game, candidate);

            int score = strategy.score(
                    candidate, evaluation);

            MoveRecommendation current =
                    new MoveRecommendation(
                            candidate,
                            evaluation,
                            score,
                            explain(candidate, evaluation));

            if (best == null
                    || current.score() > best.score()
                    || (current.score() == best.score()
                        && current.piece().getId()
                           < best.piece().getId())) {

                best = current;
            }
        }

        return Optional.ofNullable(best);
    }

    private String explain(
            MoveCandidate candidate,
            LandingEvaluation evaluation) {

        List<String> reasons = new ArrayList<>();

        if (evaluation.castleRelease()) {

            reasons.add("Release a piece from the castle");

        } else {

            reasons.add("Advance "
                    + candidate.movementDistance()
                    + " steps");
        }

        if (evaluation.finish()) {
            reasons.add("Reach the finish");
        }

        if (evaluation.capture()) {
            reasons.add("Capture an opponent");
        }

        if (evaluation.homePath()) {
            reasons.add("Move along the home path");
        }

        if (evaluation.protectedSquare()) {
            reasons.add("Land on a protected square");
        }

        if (evaluation.questionSquare()) {
            reasons.add("Land on a question square");
        }

        if (evaluation.surpriseSquare()) {
            reasons.add("Uncertain surprise effect");
        }

        if (evaluation.captureRisk()) {

            reasons.add("Risk of opponent capture");

        } else {

            reasons.add("No immediate capture threat found");
        }

        return String.join(" | ", reasons);
    }
}
