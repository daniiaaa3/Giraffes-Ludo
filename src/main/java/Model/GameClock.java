package Model;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

/**
 * Measures the elapsed game time shown with the final results (FR-8.4).
 * The clock starts when it is created, can be paused, and is frozen for
 * good when the game ends.
 *
 * MVC Component: Model
 * SRS Requirements: FR-8.4
 * Iteration: 3
 */
final class GameClock {

    private final InstantSource source;
    private final Instant startedAt;
    private Duration paused = Duration.ZERO;
    private Instant pausedAt;
    private Instant stoppedAt;

    GameClock(InstantSource source) {
        this(source, Duration.ZERO);
    }

    /** Creates a clock that already shows {@code alreadyElapsed} (resume). */
    GameClock(InstantSource source, Duration alreadyElapsed) {
        if (alreadyElapsed == null || alreadyElapsed.isNegative()) {
            throw new IllegalArgumentException(
                    "Elapsed time cannot be negative.");
        }
        this.source = source;
        this.startedAt = source.instant().minus(alreadyElapsed);
    }

    void pause() {
        if (stoppedAt == null && pausedAt == null) {
            pausedAt = source.instant();
        }
    }

    void resume() {
        if (stoppedAt == null && pausedAt != null) {
            paused = paused.plus(Duration.between(pausedAt, source.instant()));
            pausedAt = null;
        }
    }

    /** Freezes the clock; later calls change nothing. */
    Instant stop() {
        if (stoppedAt == null) {
            resume();
            stoppedAt = source.instant();
        }
        return stoppedAt;
    }

    /** @return playing time so far, without paused periods */
    Duration elapsed() {
        Instant end = stoppedAt != null ? stoppedAt
                : pausedAt != null ? pausedAt
                : source.instant();
        return Duration.between(startedAt, end).minus(paused);
    }
}
