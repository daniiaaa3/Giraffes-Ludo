package Model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import Model.EasyBoard.BoardCell;
import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Represents the complete path of a legal move
 * without modifying the game state.
 *
 * MVC Component: Model
 * Feature: Interactive Smart Board
 */
public record MovePathPreview(
        MoveCandidate candidate,
        List<BoardCell> cells,
        LandingEvaluation landing) {

    public MovePathPreview {

        Objects.requireNonNull(candidate);
        Objects.requireNonNull(cells);
        Objects.requireNonNull(landing);

        cells = List.copyOf(cells);

        if (cells.isEmpty()
                || cells.size() != candidate.movementDistance()) {

            throw new IllegalArgumentException(
                    "Invalid preview path.");
        }
    }

    public static Optional<MovePathPreview> forPiece(
            GameState game, Piece piece) {

        Objects.requireNonNull(game);

        if (piece == null
                || game.isGameOver()
                || !game.isAwaitingMove()) {

            return Optional.empty();
        }

        OptionalInt destination =
                game.previewMoveDestination(piece);

        if (destination.isEmpty()) {
            return Optional.empty();
        }

        MoveCandidate candidate = new MoveCandidate(
                piece,
                piece.getProgress(),
                destination.getAsInt());

        List<BoardCell> playerPath =
                game.getBoardTopology()
                        .getPlayerPath(piece.getColor());

        List<BoardCell> cells = playerPath.subList(
                candidate.fromProgress() + 1,
                candidate.toProgress() + 1);

        LandingEvaluation landing =
                new MoveRiskEvaluator()
                        .evaluate(game, candidate);

        return Optional.of(
                new MovePathPreview(
                        candidate, cells, landing));
    }

    public BoardCell destination() {
        return cells.get(cells.size() - 1);
    }

    public int steps() {
        return cells.size();
    }
}