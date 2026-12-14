
package Model;

import java.util.Objects;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;

/**
 * Evaluates the properties of a possible move
 * without modifying the game state.
 *
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public final class MoveRiskEvaluator {
	private final CaptureRiskEvaluator riskEvaluator =
	        new CaptureRiskEvaluator();

	public record LandingEvaluation(
	        boolean capture,
	        boolean protectedSquare,
	        boolean finish,
	        boolean homePath,
	        boolean castleRelease,
	        boolean questionSquare,
	        boolean surpriseSquare,
	        boolean captureRisk) {
	}

    public LandingEvaluation evaluate(
            GameState game, MoveCandidate candidate) {

        Objects.requireNonNull(game);
        Objects.requireNonNull(candidate);

        if (!game.getMoveCandidates().contains(candidate)) {
            throw new IllegalArgumentException(
                    "Candidate is not a current legal move.");
        }

        PlayerColor color = candidate.piece().getColor();

        int destination = candidate.toProgress();

        BoardCell cell = game.getBoardCellAt(
                color, destination).orElseThrow();

        boolean finish =
                destination == game.getFinishSteps(color);

        boolean homePath =
                destination > game.getEntrySteps(color)
                && !finish;

        boolean protectedSquare =
                game.isProtectedSquare(cell);

        boolean capture = !finish
                && game.findCaptureTarget(color, cell)
                       .isPresent();

        GameBoardTopology topology =
                game.getBoardTopology();

        boolean questionSquare =
                topology.getQuestionSquares()
                        .containsKey(cell);

        boolean surpriseSquare =
                topology.getSurpriseSquares()
                        .contains(cell);

        boolean captureRisk =
                riskEvaluator.hasRisk(game, candidate);

        return new LandingEvaluation(
                capture,
                protectedSquare,
                finish,
                homePath,
                candidate.isCastleRelease(),
                questionSquare,
                surpriseSquare,
                captureRisk);
    }
}
