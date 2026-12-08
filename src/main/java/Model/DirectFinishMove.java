package Model;

/**
 * Sends a piece straight to its final home square, as the
 * direct-to-finish surprise of Table 2 does (FR-8.1). Concrete class of
 * the Template Method pattern (see {@link PieceMove}).
 *
 * - validation: the piece must be on the board and the game still running
 * - no hook: it is not a dice move
 * - destination: the finish; no exact number is needed, and a Double
 *   Block on the way does not stop it (course clarification)
 *
 * The surprise itself (when it happens, and to whom) is not part of this
 * class.
 *
 * MVC Component: Model
 * SRS Requirements: FR-8.1, FR-3.4
 * Iteration: 3
 */
final class DirectFinishMove extends PieceMove {

    DirectFinishMove(GameState game) {
        super(game);
    }

    @Override
    void validate(Piece piece) {

        if (!game.canSendToFinish(piece)) {
            throw new IllegalArgumentException(
                    "Only a piece on the board of a running game can be "
                    + "sent to the finish.");
        }
    }

    @Override
    int destination(Piece piece) {
        return game.getFinishSteps(piece.getColor());
    }
}
