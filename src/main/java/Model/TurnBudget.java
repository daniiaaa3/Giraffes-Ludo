package Model;

/**
 * The number of personal turns a challenger may use. Turns are counted from
 * the real completed-turn events of the game, never guessed.
 */
public final class TurnBudget {

    private final int limit;
    private int used;

    public TurnBudget(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException(
                    "A challenge needs at least one turn.");
        }
        this.limit = limit;
    }

    public int limit() {
        return limit;
    }

    public int used() {
        return used;
    }

    public int remaining() {
        return Math.max(0, limit - used);
    }

    public boolean isExhausted() {
        return used >= limit;
    }

    void recordTurn() {
        used++;
    }
}
