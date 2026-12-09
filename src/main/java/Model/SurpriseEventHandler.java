package Model;

import java.util.Objects;

/**
 * Applies surprise square effects to the game.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6, FR-8.1
 * Iteration: 3
 */
public class SurpriseEventHandler {

    private final GameState game;

    public SurpriseEventHandler(GameState game) {
        this.game = Objects.requireNonNull(game);
    }

    /**
     * Sends the piece directly to its final home square,
     * ignoring movement distance and Double Blocks.
     */
    public MoveResult applyDirectToFinish(Piece piece) {
        return game.sendToFinish(piece);
    }
    /**
     * Returns the selected piece to its castle.
     */
    public MoveResult applyReturnToCastle(Piece piece) {
        return game.returnToCastle(piece);
    }
    /**
     * Moves the piece three steps backward,
     * respecting Double Blocks and capture rules.
     *
     * SRS Requirements: FR-3.6, FR-5.9
     */
    public MoveResult applyBackwardThree(Piece piece) {
        return game.moveBackward(piece, 3);
    }
}
