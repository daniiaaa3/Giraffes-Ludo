
package Model;

/**
 * Represents a legal move before it is executed.
 *
 * MVC Component: Model
 * Iteration: 3 - Smart Move Advisor
 */
public record MoveCandidate(
        Piece piece,
        int fromProgress,
        int toProgress) {

    public MoveCandidate {

        if (piece == null) {
            throw new IllegalArgumentException(
                    "Piece cannot be null.");
        }

        if (fromProgress < Piece.CASTLE_PROGRESS
                || toProgress <= fromProgress) {

            throw new IllegalArgumentException(
                    "Invalid move progress.");
        }
    }

    public boolean isCastleRelease() {

        return fromProgress == Piece.CASTLE_PROGRESS;
    }

    public int movementDistance() {

        return toProgress - fromProgress;
    }
}
