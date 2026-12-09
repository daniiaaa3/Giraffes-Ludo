package Model;

import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

/**
 * Forward movement action.
 * Uses the Template Method design pattern.
 *
 * Supports regular, Boost, UltraBoost
 * and surprise UltraBoost movement.
 *
 * MVC Component: Model
 * Iteration: 3
 */
final class ForwardMove extends PieceMove {

    private final PlayerEntry player;
    private final int steps;
    private final int specialDieValue;
    private final boolean ultraBoostSurprise;
    private final boolean deferTurnCompletion;

    private Outcome outcome;

    ForwardMove(GameState game, PlayerEntry player, int steps) {
        this(game, player, steps, 0);
    }

    ForwardMove(GameState game, PlayerEntry player,
            int steps, int specialDieValue) {

        this(game, player, steps, specialDieValue, false);
    }

    ForwardMove(GameState game, PlayerEntry player,
            int steps, int specialDieValue,
            boolean ultraBoostSurprise) {

        this(game, player, steps, specialDieValue,
                ultraBoostSurprise, false);
    }

    ForwardMove(GameState game, PlayerEntry player,
            int steps, int specialDieValue,
            boolean ultraBoostSurprise,
            boolean deferTurnCompletion) {

        super(game);

        this.player = player;
        this.steps = steps;
        this.specialDieValue = specialDieValue;
        this.ultraBoostSurprise = ultraBoostSurprise;
        this.deferTurnCompletion = deferTurnCompletion;
    }

    @Override
    void validate(Piece piece) {

        if (!game.isLegalWithDice(piece, steps,
                specialDieValue, ultraBoostSurprise)) {

            throw new IllegalArgumentException(
                    "That piece cannot move with the current dice roll.");
        }

        boolean selectable;

        if (ultraBoostSurprise) {

            selectable = game.getLegalPiecesWithBlocks(
                    player, steps, specialDieValue, true)
                    .contains(piece);

        } else if (specialDieValue == 0) {

            selectable = game.getLegalPieces(player, steps)
                    .contains(piece);

        } else {

            selectable = game.getLegalPieces(
                    player, steps, specialDieValue)
                    .contains(piece);
        }

        if (!selectable) {
            throw new IllegalArgumentException(
                    "Another piece must be selected due to Double Block rules.");
        }
    }

    @Override
    void afterValidation() {

        if (deferTurnCompletion) {
            game.consumePendingRollForLanding(player);
        } else {
            outcome = game.consumePendingRoll(player);
        }
    }

    @Override
    int destination(Piece piece) {

        if (piece.isInCastle()) {

            game.requireReleaseOnStartSquare(
                    piece.getColor(), steps);

            return 0;
        }

        int target = piece.getProgress()
                + game.movementDistance(
                        piece, steps, specialDieValue,
                        ultraBoostSurprise);

        DoubleBlockRules.MoveDecision decision =
                DoubleBlockGameAdapter.evaluateMovement(
                        game, piece, target, false);

        if (decision.status()
                == DoubleBlockRules.MoveStatus.FULL_MOVE
                || decision.status()
                == DoubleBlockRules.MoveStatus.STOP_BEFORE_BLOCK) {

            return decision.destinationIndex();
        }

        throw new IllegalStateException(
                "The selected piece cannot move due to Double Block rules.");
    }

    Outcome outcome() {
        return outcome;
    }
}