package Model;

import java.util.Objects;

/**
 * The player's preferences: sound effects on or off, their volume, the
 * animation speed and the default turn timer. Immutable; the {@code with...} methods return a changed
 * copy.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public record GameSettings(
        boolean soundEnabled,
        int volume,
        AnimationSpeed animationSpeed,
        TurnTimerOption turnTimer) {

    public static final int MIN_VOLUME = 0;
    public static final int MAX_VOLUME = 100;
    public static final int DEFAULT_VOLUME = 70;

    public GameSettings {
        Objects.requireNonNull(animationSpeed, "Animation speed is missing.");
        Objects.requireNonNull(turnTimer, "Turn timer is missing.");
        if (volume < MIN_VOLUME || volume > MAX_VOLUME) {
            throw new IllegalArgumentException(
                    "Volume must be between 0 and 100.");
        }
    }

    /** The turn timer every new match starts with unless the player chooses otherwise. */
    public static final TurnTimerOption DEFAULT_TURN_TIMER = TurnTimerOption.SECONDS_30;

    /** The original three settings, with the default turn timer. */
    public GameSettings(boolean soundEnabled, int volume,
            AnimationSpeed animationSpeed) {
        this(soundEnabled, volume, animationSpeed, DEFAULT_TURN_TIMER);
    }

    /** @return sound on, volume 70, normal speed, 30 second turn timer */
    public static GameSettings defaults() {
        return new GameSettings(true, DEFAULT_VOLUME, AnimationSpeed.NORMAL,
                DEFAULT_TURN_TIMER);
    }

    public GameSettings withSoundEnabled(boolean enabled) {
        return new GameSettings(enabled, volume, animationSpeed, turnTimer);
    }

    /** Volume is limited to the range 0 to 100. */
    public GameSettings withVolume(int newVolume) {
        return new GameSettings(soundEnabled,
                Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, newVolume)),
                animationSpeed, turnTimer);
    }

    public GameSettings withAnimationSpeed(AnimationSpeed speed) {
        return new GameSettings(soundEnabled, volume, speed, turnTimer);
    }

    /** The turn timer that new matches start with. */
    public GameSettings withTurnTimer(TurnTimerOption option) {
        return new GameSettings(soundEnabled, volume, animationSpeed, option);
    }

    /** @return true if sounds will actually be heard */
    public boolean isAudible() {
        return soundEnabled && volume > 0;
    }
}
