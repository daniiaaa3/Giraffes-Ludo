package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Deterministic tests of the turn countdown: no real time is ever waited. */
class TurnTimerTest {

    /** A clock the test moves by hand. */
    private static final class FakeClock implements java.util.function.LongSupplier {
        long now = 1_000_000;

        @Override
        public long getAsLong() {
            return now;
        }
    }

    private final FakeClock clock = new FakeClock();
    private final TurnTimer timer = new TurnTimer(clock);

    /** Moves time in 100 ms observations, like the real ticker. */
    private boolean run(Object key, boolean interactive, long millis) {
        boolean expired = false;
        for (long t = 0; t < millis; t += 100) {
            clock.now += 100;
            expired |= timer.observe(key, interactive);
        }
        return expired;
    }

    @Test
    void offNeverCountsOrExpires() {
        timer.configure(TurnTimerOption.OFF);
        assertFalse(timer.isEnabled());
        assertFalse(run("p1", true, 500_000));
        assertFalse(timer.isExpired());
    }

    @Test
    void theOptionsAreOffThirtySixtyAndNinety() {
        assertEquals(java.util.List.of(0, 30, 60, 90),
                java.util.Arrays.stream(TurnTimerOption.values())
                        .map(TurnTimerOption::getSeconds).toList());
        assertEquals(TurnTimerOption.OFF, TurnTimerOption.fromSeconds(45));
        assertEquals(TurnTimerOption.SECONDS_60, TurnTimerOption.fromSeconds(60));
    }

    @Test
    void countsDownWhileThePlayerCanAct() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1", true);
        run("p1", true, 12_000);
        assertEquals(18_000, timer.getRemainingMillis());
        assertEquals(0.6, timer.getFraction(), 1e-9);
    }

    @Test
    void warnsWhenTenSecondsRemain() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1", true);
        run("p1", true, 19_000);
        assertFalse(timer.isWarning(), "11 s left");
        run("p1", true, 1_000);
        assertTrue(timer.isWarning(), "10 s left");
        assertEquals(10_000, timer.getRemainingMillis());
    }

    @Test
    void expiresExactlyOnceAndOnlyWhenThePlayerCanAct() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1", true);
        assertFalse(run("p1", true, 29_900));
        assertTrue(run("p1", true, 100), "reaches zero");
        assertFalse(run("p1", true, 5_000), "reported only once");
        assertTrue(timer.isExpired());
    }

    @Test
    void aQuestionOrAnimationPausesAndResumesWithoutLosingTime() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1", true);
        run("p1", true, 10_000);                       // 20 s left
        assertFalse(run("p1", false, 120_000));        // a long question
        assertEquals(20_000, timer.getRemainingMillis(),
                "nothing is charged while the player cannot act");
        run("p1", true, 5_000);
        // Five seconds of observations, but the first one only marks the
        // moment play resumed (that 100 ms step is not charged).
        assertEquals(15_100, timer.getRemainingMillis(),
                "counting continues from the same value, no time added back");
    }

    @Test
    void zeroReachedDuringADialogExpiresOnlyAfterItCloses() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1", true);
        run("p1", true, 29_900);
        assertFalse(run("p1", false, 60_000), "a dialog is open");
        assertEquals(100, timer.getRemainingMillis());
        assertTrue(run("p1", true, 200), "the turn ends once play resumes");
    }

    @Test
    void aSuspendedTickerIsNotChargedToThePlayer() {
        timer.configure(TurnTimerOption.SECONDS_60);
        timer.observe("p1", true);
        run("p1", true, 5_000);                        // 55 s left
        timer.suspend();                               // e.g. leave-game dialog
        clock.now += 40_000;
        timer.observe("p1", true);
        assertEquals(55_000, timer.getRemainingMillis());
    }

    @Test
    void aVeryLongGapBetweenObservationsIsTreatedAsASuspension() {
        timer.configure(TurnTimerOption.SECONDS_60);
        timer.observe("p1", true);
        clock.now += 30_000;
        timer.observe("p1", true);
        assertEquals(60_000, timer.getRemainingMillis());
    }

    @Test
    void anotherPlayerOrAnExtraRollStartsAFreshCountdown() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("p1#0#0", true);
        run("p1#0#0", true, 25_000);
        timer.observe("p2#0#0", true);
        assertEquals(30_000, timer.getRemainingMillis(), "next player");
        run("p2#0#0", true, 20_000);
        timer.observe("p2#0#1", true);                 // extra roll segment
        assertEquals(30_000, timer.getRemainingMillis(), "extra roll");
        assertFalse(timer.isExpired());
    }

    @Test
    void eachFreshCountdownCanExpireAgain() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.observe("a", true);
        assertTrue(run("a", true, 30_000));
        timer.observe("b", true);
        assertTrue(run("b", true, 30_000));
    }

    @Test
    void aRestoredCountdownKeepsItsRemainingTimeForTheFirstTurnOnly() {
        timer.configure(TurnTimerOption.SECONDS_60);
        timer.restore(12_000);
        timer.observe("p1", true);
        assertEquals(12_000, timer.getRemainingMillis());
        run("p1", true, 2_000);
        assertEquals(10_000, timer.getRemainingMillis());
        timer.observe("p2", true);
        assertEquals(60_000, timer.getRemainingMillis());
    }

    @Test
    void restoreClampsToTheLimit() {
        timer.configure(TurnTimerOption.SECONDS_30);
        timer.restore(999_000);
        timer.observe("p1", true);
        assertEquals(30_000, timer.getRemainingMillis());
    }
}
