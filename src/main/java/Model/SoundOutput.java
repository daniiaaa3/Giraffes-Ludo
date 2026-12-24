package Model;

/**
 * Where sounds actually come out. The game talks to this small interface so
 * the real speakers can be replaced by a fake in tests.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public interface SoundOutput {

    /**
     * Plays the effect without blocking the caller.
     *
     * @param volume 0.0 (silent) to 1.0 (full)
     */
    void play(SoundEffect effect, double volume);
}
