package View;

/**
 * The seven gameplay reactions an expressive piece can show.
 * Each one is started by a real game event, never by a timer of its own.
 *
 * MVC Component: View
 */
public enum PieceReaction {

    /** The owner rolled a six. */
    HAPPY_DICE_SIX(PieceExpression.EXCITED, 1100),
    /** The piece is hopping along its path (shown on the moving piece). */
    WALKING(PieceExpression.HAPPY, 0),
    /** The piece landed on a protected square. */
    SAFE_SQUARE_SPARKLE(PieceExpression.RELIEVED, 1300),
    /** The piece was captured and returns to its castle. */
    CAPTURED(PieceExpression.SAD, 1800),
    /** The owner answered a question correctly. */
    CORRECT_ANSWER(PieceExpression.CELEBRATING, 1400),
    /** The owner answered a question wrongly. */
    WRONG_ANSWER(PieceExpression.DISAPPOINTED, 1400),
    /** The piece reached home. */
    HOME_VICTORY(PieceExpression.JOYFUL, 2600);

    private final PieceExpression expression;
    private final int millis;

    PieceReaction(PieceExpression expression, int millis) {
        this.expression = expression;
        this.millis = millis;
    }

    /** @return the face shown during this reaction */
    public PieceExpression expression() {
        return expression;
    }

    /** @return how long the face is held at normal animation speed */
    public int holdMillis() {
        return millis;
    }
}
