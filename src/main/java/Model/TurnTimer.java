package Model;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * The countdown behind the Smart Turn Timer. It contains no JavaFX: the
 * caller reports what is happening and the timer decides how much time has
 * really been used.
 *
 * <p>Rules that keep it fair:
 * <ul>
 * <li>Time is only used up between two observations that are both
 *     <em>interactive</em> (the player can act: no question, surprise, dialog
 *     or animation is running). Everything else pauses the countdown, and it
 *     resumes with exactly the time that was left.</li>
 * <li>A new "turn key" (another player, a completed turn, or an extra roll)
 *     starts a fresh countdown.</li>
 * <li>The expiry is reported exactly once per countdown.</li>
 * <li>The clock is injected, so tests never wait for real time.</li>
 * </ul>
 *
 * Assignment 7 - Bonus 4 (Smart Turn Timer).
 */
public final class TurnTimer {

    /** The countdown shows a warning when this much time is left. */
    public static final long WARNING_MILLIS = 10_000;

    /**
     * A gap longer than this between two observations means the caller was
     * suspended (for example a dialog stopped the ticker). That gap is
     * never charged to the player.
     */
    static final long MAX_GAP_MILLIS = 2_000;

    private final LongSupplier clockMillis;

    private long limitMillis;
    private long remainingMillis;
    private Object currentKey;
    private long lastObserved = -1;
    private boolean lastInteractive;
    private boolean expiredReported;
    private boolean restorePending;

    /** @param clockMillis a monotonic clock in milliseconds */
    public TurnTimer(LongSupplier clockMillis) {
        this.clockMillis = Objects.requireNonNull(clockMillis);
    }

    /** A timer driven by the real monotonic clock. */
    public static TurnTimer system() {
        return new TurnTimer(() -> System.nanoTime() / 1_000_000L);
    }

    /** Sets the limit and starts over. */
    public void configure(TurnTimerOption option) {
        limitMillis = Objects.requireNonNull(option).getSeconds() * 1000L;
        remainingMillis = limitMillis;
        currentKey = null;
        lastObserved = -1;
        expiredReported = false;
        restorePending = false;
    }

    public boolean isEnabled() {
        return limitMillis > 0;
    }

    public long getLimitMillis() {
        return limitMillis;
    }

    public long getRemainingMillis() {
        return remainingMillis;
    }

    /** @return the share of the time that is left, 0.0 to 1.0 */
    public double getFraction() {
        return limitMillis == 0 ? 0 : (double) remainingMillis / limitMillis;
    }

    /** @return true while 10 seconds or less (but not zero) are left */
    public boolean isWarning() {
        return isEnabled() && remainingMillis > 0
                && remainingMillis <= WARNING_MILLIS;
    }

    public boolean isExpired() {
        return isEnabled() && remainingMillis <= 0;
    }

    /**
     * Continues a saved countdown: the next turn key keeps this remaining
     * time instead of starting a fresh countdown.
     */
    public void restore(long savedRemainingMillis) {
        if (!isEnabled()) {
            return;
        }
        remainingMillis = Math.max(0,
                Math.min(limitMillis, savedRemainingMillis));
        restorePending = true;
        currentKey = null;
        lastObserved = -1;
        expiredReported = false;
    }

    /** The caller is about to stop observing (for example during a dialog). */
    public void suspend() {
        lastObserved = -1;
    }

    /**
     * Reports the current situation.
     *
     * @param turnKey     identifies the current turn segment; a different key
     *                    starts a fresh countdown
     * @param interactive true only when the player could act right now
     * @return true exactly once, when the countdown has reached zero while
     *         the player could act
     */
    public boolean observe(Object turnKey, boolean interactive) {
        long now = clockMillis.getAsLong();
        if (!isEnabled()) {
            lastObserved = now;
            return false;
        }
        if (!Objects.equals(turnKey, currentKey)) {
            currentKey = turnKey;
            if (restorePending) {
                restorePending = false;
            } else {
                remainingMillis = limitMillis;
            }
            expiredReported = false;
        } else if (lastObserved >= 0 && lastInteractive && interactive) {
            long used = now - lastObserved;
            if (used > 0 && used <= MAX_GAP_MILLIS) {
                remainingMillis = Math.max(0, remainingMillis - used);
            }
        }
        lastObserved = now;
        lastInteractive = interactive;

        if (interactive && remainingMillis <= 0 && !expiredReported) {
            expiredReported = true;
            return true;
        }
        return false;
    }
}
