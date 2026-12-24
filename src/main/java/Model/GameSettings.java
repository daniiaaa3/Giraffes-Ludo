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

    /** Settings with the turn timer off (the original three settings). */
    public GameSettings(boolean soundEnabled, int volume,
            AnimationSpeed animationSpeed) {
        this(soundEnabled, volume, animationSpeed, TurnTimerOption.OFF);
    }

    /** @return the original settings: sound on, volume 70, normal speed, no timer */
    public static GameSettings defaults() {
        return new GameSettings(true, DEFAULT_VOLUME, AnimationSpeed.NORMAL,
                TurnTimerOption.OFF);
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
