package View;

/**
 * Facial expressions of the expressive Ludo pieces.
 *
 * Each expression is only a handful of numbers (eye height, mouth curve,
 * mouth opening, brow tilt, blush). {@link PieceFace} turns them into
 * JavaFX shapes, so no image files are needed.
 *
 * MVC Component: View
 */
public enum PieceExpression {

    /** Resting face. */
    NEUTRAL(1.0, 0.35, 0.0, 0.0, 0.0),
    /** Walking and general contentment. */
    HAPPY(1.0, 0.85, 0.35, 0.0, 0.45),
    /** A rolled six or a correct answer. */
    EXCITED(1.15, 1.0, 0.95, 0.0, 0.55),
    /** Standing on a protected square. */
    RELIEVED(0.3, 0.75, 0.0, 0.0, 0.5),
    /** Captured piece. */
    SAD(0.9, -0.85, 0.0, 0.7, 0.0),
    /** Wrong answer. */
    DISAPPOINTED(0.65, -0.55, 0.0, 0.45, 0.0),
    /** Correct answer celebration. */
    CELEBRATING(0.3, 1.0, 0.8, 0.0, 0.6),
    /** Reached home. */
    JOYFUL(0.3, 1.0, 1.0, 0.0, 0.7);

    private final double eyeOpen;
    private final double mouthCurve;
    private final double mouthOpen;
    private final double browTilt;
    private final double blush;

    PieceExpression(double eyeOpen, double mouthCurve, double mouthOpen,
            double browTilt, double blush) {
        this.eyeOpen = eyeOpen;
        this.mouthCurve = mouthCurve;
        this.mouthOpen = mouthOpen;
        this.browTilt = browTilt;
        this.blush = blush;
    }

    /** @return eye height factor (1 = round open eye, small = happy squint) */
    public double eyeOpen() {
        return eyeOpen;
    }

    /** @return -1 (frown) to 1 (broad smile) */
    public double mouthCurve() {
        return mouthCurve;
    }

    /** @return 0 (closed mouth) to 1 (wide open) */
    public double mouthOpen() {
        return mouthOpen;
    }

    /** @return how far the inner brow ends are raised (sad look), 0 = no brows */
    public double browTilt() {
        return browTilt;
    }

    /** @return cheek blush opacity */
    public double blush() {
        return blush;
    }
}
