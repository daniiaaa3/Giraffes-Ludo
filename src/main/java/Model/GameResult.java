package Model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import Model.GameSetup.PlayerEntry;

/**
 * The final results of a completed match (FR-8.4). It is immutable and
 * holds everything a results screen or a game history needs.
 *
 * @param ranking     all players, first place first
 * @param difficulty  the difficulty the match was played on
 * @param duration    elapsed game time
 * @param completedAt when the game ended
 *
 * MVC Component: Model
 * SRS Requirements: FR-8.2, FR-8.3, FR-8.4
 * Iteration: 3
 */
public record GameResult(List<PlayerEntry> ranking,
                         GameDifficulty difficulty,
                         Duration duration,
                         Instant completedAt) {

    /**
     * @throws IllegalArgumentException if a value is missing or fewer
     *         than two players are ranked
     */
    public GameResult {

        if (ranking == null || difficulty == null || duration == null
                || completedAt == null || ranking.size() < 2) {
            throw new IllegalArgumentException(
                    "A result needs a ranking, difficulty, duration "
                    + "and completion time.");
        }

        ranking = List.copyOf(ranking);
    }
}
