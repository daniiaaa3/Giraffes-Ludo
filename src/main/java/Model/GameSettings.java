package Model;

import java.util.Objects;

/**
 * Immutable player preferences for sound, animation,
 * turn timer and visual appearance.
 */
public record GameSettings(
        boolean soundEnabled,
        int volume,
        AnimationSpeed animationSpeed,
        TurnTimerOption turnTimer,
        GameTheme theme,
        AccessibilitySettings accessibility) {

    public static final int MIN_VOLUME = 0;
    public static final int MAX_VOLUME = 100;
    public static final int DEFAULT_VOLUME = 70;

    public static final TurnTimerOption DEFAULT_TURN_TIMER =
            TurnTimerOption.SECONDS_30;

    public static final GameTheme DEFAULT_THEME =
            GameTheme.CLASSIC_PASTEL;

    public GameSettings {
        Objects.requireNonNull(animationSpeed,
                "Animation speed is missing.");

        Objects.requireNonNull(turnTimer,
                "Turn timer is missing.");

        Objects.requireNonNull(theme,
                "Game theme is missing.");

        Objects.requireNonNull(accessibility,
                "Accessibility settings are missing.");

        if (volume < MIN_VOLUME || volume > MAX_VOLUME) {
            throw new IllegalArgumentException(
                    "Volume must be between 0 and 100.");
        }
    }

    public GameSettings(boolean soundEnabled, int volume,
            AnimationSpeed animationSpeed) {

        this(soundEnabled, volume, animationSpeed,
                DEFAULT_TURN_TIMER, DEFAULT_THEME);
    }

    public GameSettings(boolean soundEnabled, int volume,
            AnimationSpeed animationSpeed,
            TurnTimerOption turnTimer) {

        this(soundEnabled, volume, animationSpeed,
                turnTimer, DEFAULT_THEME);
    }

    public GameSettings(boolean soundEnabled, int volume,
            AnimationSpeed animationSpeed,
            TurnTimerOption turnTimer, GameTheme theme) {

        this(soundEnabled, volume, animationSpeed,
                turnTimer, theme, AccessibilitySettings.defaults());
    }

    public static GameSettings defaults() {
        return new GameSettings(
                true,
                DEFAULT_VOLUME,
                AnimationSpeed.NORMAL,
                DEFAULT_TURN_TIMER,
                DEFAULT_THEME);
    }

    public GameSettings withSoundEnabled(boolean enabled) {
        return new GameSettings(
                enabled, volume, animationSpeed,
                turnTimer, theme, accessibility);
    }

    public GameSettings withVolume(int newVolume) {
        return new GameSettings(
                soundEnabled,
                Math.max(MIN_VOLUME,
                        Math.min(MAX_VOLUME, newVolume)),
                animationSpeed,
                turnTimer, theme, accessibility);
    }

    public GameSettings withAnimationSpeed(AnimationSpeed speed) {
        return new GameSettings(
                soundEnabled, volume, speed,
                turnTimer, theme, accessibility);
    }

    public GameSettings withTurnTimer(TurnTimerOption option) {
        return new GameSettings(
                soundEnabled, volume, animationSpeed,
                option, theme, accessibility);
    }

    public GameSettings withTheme(GameTheme newTheme) {
        return new GameSettings(
                soundEnabled, volume, animationSpeed,
                turnTimer, newTheme, accessibility);
    }

    public GameSettings withAccessibility(
            AccessibilitySettings preferences) {

        return new GameSettings(
                soundEnabled, volume, animationSpeed,
                turnTimer, theme, preferences);
    }

    public boolean isAudible() {
        return soundEnabled && volume > 0;
    }
}