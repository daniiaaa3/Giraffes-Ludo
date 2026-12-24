package Model;

/**
 * How long a player may take for one turn: off, or 30, 60 or 90 seconds.
 *
 * Assignment 7 - Bonus 4 (Smart Turn Timer).
 */
public enum TurnTimerOption {

    OFF(0, "Off"),
    SECONDS_30(30, "30 seconds"),
    SECONDS_60(60, "60 seconds"),
    SECONDS_90(90, "90 seconds");

    private final int seconds;
    private final String label;

    TurnTimerOption(int seconds, String label) {
        this.seconds = seconds;
        this.label = label;
    }

    /** @return the time limit in seconds, 0 when the timer is off */
    public int getSeconds() {
        return seconds;
    }

    public String getLabel() {
        return label;
    }

    public boolean isOn() {
        return seconds > 0;
    }

    /**
     * @return the option with exactly this many seconds; any other value
     *         (for example from a damaged file) means Off
     */
    public static TurnTimerOption fromSeconds(int seconds) {
        for (TurnTimerOption option : values()) {
            if (option.seconds == seconds) {
                return option;
            }
        }
        return OFF;
    }

    /** Finds an option from its label, ignoring case; Off if unknown. */
    public static TurnTimerOption fromLabel(String label) {
        for (TurnTimerOption option : values()) {
            if (option.label.equalsIgnoreCase(label == null ? "" : label.trim())) {
                return option;
            }
        }
        return OFF;
    }
}
