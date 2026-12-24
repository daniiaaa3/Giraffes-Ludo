package Model;

/**
 * One measurable goal of a challenge (Strategy pattern). An objective reads
 * real game events or the real board and reports how far along it is; the
 * challenge combines objectives with a turn budget. Adding a new challenge
 * means composing objectives, not writing another chain of conditions.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public interface ChallengeObjective extends GameEventListener {

    /** Short label shown next to the progress indicator. */
    String label();

    /** Progress made so far, from 0 to {@link #target()}. */
    int current();

    /** The value at which the objective is complete. */
    int target();

    default boolean isComplete() {
        return current() >= target();
    }

    /** Re-reads the real board for objectives that depend on it. */
    default void evaluate() {
    }
}
