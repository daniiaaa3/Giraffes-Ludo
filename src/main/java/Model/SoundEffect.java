package Model;

/**
 * The sound effects of the game. Each one is a small WAV file packaged in
 * the application under /sounds.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public enum SoundEffect {

    DICE_ROLL("dice-roll"),
    PIECE_MOVE("piece-move"),
    CAPTURE("capture"),
    CORRECT_ANSWER("correct"),
    WRONG_ANSWER("wrong"),
    SURPRISE("surprise"),
    VICTORY("victory"),
    DEFEAT("defeat"),
    TURN_TIMEOUT("turn-timeout");

    private final String fileName;

    SoundEffect(String fileName) {
        this.fileName = fileName;
    }

    /** @return the classpath location of the packaged WAV file */
    public String getResourcePath() {
        return "/sounds/" + fileName + ".wav";
    }
}
