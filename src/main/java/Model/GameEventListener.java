package Model;

import Model.GameSetup.PlayerEntry;

/**
 * Observer of real events in a running match.
 *
 * The gameplay controller reports each event once, exactly when the
 * original game logic produces it. Challenge Mode (and anything else that
 * wants to follow a match) listens here, so no rule is duplicated and no
 * manual confirmation is needed. Every method is optional.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public interface GameEventListener {

    /** A piece of {@code victim} was sent back to its castle by {@code capturer}. */
    default void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
    }

    /** {@code player} answered a question square's question. */
    default void onQuestionAnswered(PlayerEntry player, boolean correct) {
    }

    /** {@code player} finished a complete turn (including extra rolls). */
    default void onTurnCompleted(PlayerEntry player) {
    }

    /** {@code player} rolled the dice (reported as the roll starts). */
    default void onDiceRolled(PlayerEntry player, int steps) {
    }

    /**
     * A piece came to rest on a board square after a real move (including
     * moves caused by questions and surprises). Fired before any question
     * or surprise on that square is resolved.
     */
    default void onPieceLanded(PlayerEntry mover, Piece piece) {
    }

    /** A piece of {@code player} starts moving on the board. */
    default void onPieceMoved(PlayerEntry player) {
    }

    /** {@code player} landed on a surprise square and its effect starts. */
    default void onSurpriseTriggered(PlayerEntry player) {
    }

    /**
     * {@code player}'s turn time ran out and the turn was ended for them
     * (Smart Turn Timer). Fired once per timeout.
     */
    default void onTurnTimedOut(PlayerEntry player) {
    }

    /** The match ended. */
    default void onGameOver() {
    }

    /**
     * The match is at rest again: no animation, question or surprise is
     * running. A safe moment to change screens.
     */
    default void onEffectsSettled() {
    }
}
