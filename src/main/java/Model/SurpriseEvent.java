package Model;

/**
 * Defines surprise events and their probabilities.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public enum SurpriseEvent {

    DIRECT_TO_FINISH(10),
    MOVE_OPPONENT_BACKWARD(10),
    RETURN_TO_CASTLE(10),
    MOVE_BACKWARD_THREE(30),
    SKIP_NEXT_TURN(30),
    ULTRABOOST_BONUS_TURN(10);

    private final int probability;

    SurpriseEvent(int probability) {
        this.probability = probability;
    }

    public int getProbability() {
        return probability;
    }
}