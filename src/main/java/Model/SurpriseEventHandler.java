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
}
