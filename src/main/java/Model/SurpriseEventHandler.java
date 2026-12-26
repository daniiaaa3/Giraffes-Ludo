package Model;

import java.util.Objects;
import java.util.List;
import Model.GameSetup.PlayerEntry;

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
    /**
     * Returns all opponent pieces eligible for backward movement.
     * An empty list means the surprise event is cancelled.
     */
    public List<Piece> getMovableOpponentPieces(PlayerEntry player) {

        game.getPieces(player);

        return game.getPlayers().stream()
                .filter(opponent -> game.areOpponents(player.color(), opponent.color()))
                .flatMap(opponent -> game.getPieces(opponent).stream())
                .filter(game::canMoveBackward)
                .filter(piece -> piece.getState() == Piece.State.TRACK)
                .filter(piece -> piece.getProgress() > 0)
                .toList();
    }

    /**
     * Moves the selected opponent piece backward by half
     * the regular dice result, rounded up.
     *
     * SRS Requirements: FR-3.6
     */
    public MoveResult applyOpponentBackward(
            PlayerEntry player, Piece opponentPiece, int diceValue) {

        if (diceValue < 1 || diceValue > 6) {
            throw new IllegalArgumentException(
                    "Dice value must be between 1 and 6.");
        }

        if (!getMovableOpponentPieces(player).contains(opponentPiece)) {
            throw new IllegalArgumentException(
                    "The selected opponent piece cannot move backward.");
        }

        int steps = (diceValue + 1) / 2;

        return game.moveBackward(opponentPiece, steps);
    }
    /**
     * Applies the non-cumulative skipped-turn penalty.
     */
    public void applySkipNextTurn(PlayerEntry player) {
        game.skipNextTurn(player);
    }
    /**
     * Applies the special UltraBoost bonus roll.
     *
     * SRS Requirements: FR-6.9, FR-6.10
     */
    public TurnRollRules.Outcome applyUltraBoostBonusTurn(
            PlayerEntry player, int steps, int ultraBoost) {

        return game.recordUltraBoostSurpriseRoll(
                player, steps, ultraBoost);
    }
}

