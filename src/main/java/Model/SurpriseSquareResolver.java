package Model;

import java.util.Objects;
import Model.EasyBoard.BoardCell;

/**
 * Detects actual landings on surprise squares.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6, FR-3.7, FR-4.6
 * Iteration: 3
 */
public final class SurpriseSquareResolver {

    private SurpriseSquareResolver() {
        // Utility class.
    }

    public static boolean atCell(
            GameBoardTopology topology, BoardCell cell) {

        Objects.requireNonNull(topology);

        return cell != null
                && topology.getSurpriseSquares().contains(cell);
    }

    public static boolean forPiece(
            GameState game, Piece piece) {

        Objects.requireNonNull(game);
        Objects.requireNonNull(piece);

        if (game.isGameOver()
                || piece.isInCastle()
                || piece.isFinished()) {
            return false;
        }

        return game.getBoardCell(piece)
                .map(cell -> atCell(
                        game.getBoardTopology(), cell))
                .orElse(false);
    }

    public static boolean isSurpriseLanding(
            GameState game, MoveResult move) {

        Objects.requireNonNull(game);
        Objects.requireNonNull(move);

        if (move.fromProgress() == move.toProgress()) {
            return false;
        }

        if (move.piece().getProgress() != move.toProgress()) {
            return false;
        }

        return forPiece(game, move.piece());
    }
}