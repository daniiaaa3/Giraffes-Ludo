package Model;

/**
 * Returns a piece to its castle.
 *
 * Design Pattern: Template Method
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
final class ReturnToCastleMove extends PieceMove {

    ReturnToCastleMove(GameState game) {
        super(game);
    }

    @Override
    void validate(Piece piece) {
        if (!game.canMoveBackward(piece)) {
            throw new IllegalArgumentException(
                    "Only a piece on the board can return to its castle.");
        }
    }

    @Override
    int destination(Piece piece) {
        return Piece.CASTLE_PROGRESS;
    }
}