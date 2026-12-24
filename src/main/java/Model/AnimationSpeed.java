package Model;

/**
 * How fast the game's animations play. Normal is the original speed.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public enum AnimationSpeed {

    NORMAL("Normal", 1.0),
    FAST("Fast", 2.0);

    private final String label;
    private final double factor;

    AnimationSpeed(String label, double factor) {
        this.label = label;
        this.factor = factor;
    }

    public String getLabel() {
        return label;
    }

    /** @return how many times faster than the original animations play */
    public double getFactor() {
        return factor;
    }
}
