package Model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Holds the current {@link GameSettings}, saves every change and tells
 * listeners (the Settings screen, the animation system) about it.
 *
 * A change is applied immediately even if it cannot be written to disk;
 * the failure is then available from {@link #getLastSaveError()}.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public final class SettingsService {

    private final SettingsRepository repository;
    private final List<Consumer<GameSettings>> listeners = new ArrayList<>();
    private GameSettings current;
    private IOException lastSaveError;

    public SettingsService(SettingsRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        this.current = repository.load();
    }

    public GameSettings getSettings() {
        return current;
    }

    /** @return why the last attempt to write the settings failed, or null */
    public IOException getLastSaveError() {
        return lastSaveError;
    }

    /** The listener is called now and after every change. */
    public void addListener(Consumer<GameSettings> listener) {
        listeners.add(Objects.requireNonNull(listener));
        listener.accept(current);
    }

    public void setSoundEnabled(boolean enabled) {
        change(current.withSoundEnabled(enabled), true);
    }

    /**
     * Changes the volume (0-100).
     *
     * @param persist false while a slider is still being dragged; call
     *        {@link #persist()} when it is released
     */
    public void setVolume(int volume, boolean persist) {
        change(current.withVolume(volume), persist);
    }

    public void setAnimationSpeed(AnimationSpeed speed) {
        change(current.withAnimationSpeed(speed), true);
    }

    /** Chooses the turn timer that new matches start with. */
    public void setTurnTimer(TurnTimerOption option) {
        change(current.withTurnTimer(option), true);
    }

    /**
     * Applies and persists the selected visual theme.
     */
    public void setTheme(GameTheme theme) {
        change(current.withTheme(theme), true);
    }

    /** Applies and persists accessibility preferences. */
    public void setAccessibility(AccessibilitySettings preferences) {
        change(current.withAccessibility(preferences), true);
    }

    /** Restores the original settings and stores them. */
    public void resetToDefaults() {
        change(GameSettings.defaults(), true);
    }

    /** Writes the current settings to disk. */
    public void persist() {
        try {
            repository.save(current);
            lastSaveError = null;
        } catch (IOException | RuntimeException e) {
            lastSaveError = e instanceof IOException io
                    ? io : new IOException(e);
        }
    }

    private void change(GameSettings next, boolean persist) {
        boolean different = !next.equals(current);
        current = next;
        if (persist) {
            persist();
        }
        if (different) {
            for (Consumer<GameSettings> listener : List.copyOf(listeners)) {
                listener.accept(current);
            }
        }
    }
}
