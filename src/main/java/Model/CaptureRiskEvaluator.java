package Model;

import java.util.ArrayList;
import java.util.List;

import Model.DoubleBlockRules.MoveStatus;
import Model.DoubleBlockRules.PiecePosition;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Estimates capture risk after a hypothetical move.
 *
 * Does not modify the actual game state.
 *
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
final class CaptureRiskEvaluator {

    boolean hasRisk(GameState game, MoveCandidate candidate) {

        Piece mover = candidate.piece();
        PlayerColor color = mover.getColor();

        BoardCell landing = game.getBoardCellAt(
                color, candidate.toProgress()).orElseThrow();

        if (game.isProtectedSquare(landing)
                || candidate.toProgress()
                        == game.getFinishSteps(color)) {

            return false;
        }

        Piece captured = game.findCaptureTarget(
                color, landing).orElse(null);

        // Create a hypothetical board after the move.
        List<PiecePosition> positions = new ArrayList<>(
                DoubleBlockGameAdapter.getBoardPositions(game));

        game.getBoardCell(mover).ifPresent(cell ->
                positions.remove(new PiecePosition(color, cell)));

        if (captured != null) {

            BoardCell capturedCell =
                    game.getBoardCell(captured).orElseThrow();

            positions.remove(new PiecePosition(
                    captured.getColor(), capturedCell));
        }

        positions.add(new PiecePosition(color, landing));

        int minSpecial = game.getDifficulty()
                == GameDifficulty.EASY ? 0 : 1;

        int maxSpecial = switch (game.getDifficulty()) {
            case EASY -> 0;
            case MEDIUM -> 3;
            case HARD -> 6;
        };

        for (PlayerEntry opponent : game.getPlayers()) {

            if (!game.areOpponents(opponent.color(), color)) {
                continue;
            }

            long targets = positions.stream()
                    .filter(p -> game.areOpponents(opponent.color(), p.owner()))
                    .filter(p -> p.cell().equals(landing))
                    .count();

            if (targets != 1) {
                continue;
            }

            for (int steps = 1; steps <= 6; steps++) {

                for (int special = minSpecial;
                        special <= maxSpecial; special++) {

                    if (canCaptureWithRoll(
                            game, opponent, captured,
                            landing, positions, steps, special)) {

                        return true;
                    }
                }
            }
        }

        return false;
    }

    private boolean canCaptureWithRoll(
            GameState game,
            PlayerEntry opponent,
            Piece captured,
            BoardCell landing,
            List<PiecePosition> positions,
            int steps,
            int special) {

        PlayerColor color = opponent.color();

        List<BoardCell> path = game.getBoardTopology()
                .getPlayerPath(color);

        int finish = game.getFinishSteps(color);

        boolean hasFullMove = false;
        boolean partialCapture = false;

        for (Piece piece : game.getPieces(opponent)) {

            if (piece == captured || piece.isInCastle()) {

                if (AdvancedDiceMovementCalculator
                        .canReleaseFromCastle(steps)
                        && DoubleBlockRules.canReleaseOnStart(
                                positions, color, path.get(0))) {

                    hasFullMove = true;
                }

                continue;
            }

            if (piece.isFinished()) {
                continue;
            }

            int distance = game.movementDistance(
                    piece, steps, special);

            int target = piece.getProgress() + distance;

            if (distance <= 0 || target > finish) {
                continue;
            }

            var decision = DoubleBlockRules.evaluateMove(
                    path,
                    piece.getProgress(),
                    target,
                    color,
                    positions,
                    false);

            int destination = decision.destinationIndex();

            boolean reachesTarget =
                    destination != finish
                    && path.get(destination).equals(landing);

            if (decision.status() == MoveStatus.FULL_MOVE) {

                hasFullMove = true;

                if (reachesTarget) {
                    return true;
                }

            } else if (decision.status()
                    == MoveStatus.STOP_BEFORE_BLOCK
                    && reachesTarget) {

                partialCapture = true;
            }
        }

        return !hasFullMove && partialCapture;
    }
}

