package Model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Represents a completed game stored in the game history.
 *
 * MVC Component: Model
 * SRS Requirements: FR-9.2, FR-9.6
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
public record GameHistoryRecord(
        long gameId,
        GameDifficulty difficulty,
        LocalDateTime completedAt,
        List<String> ranking,
        Duration duration) {

    public GameHistoryRecord {

        if (gameId <= 0) {
            throw new IllegalArgumentException(
                    "Game ID must be positive.");
        }

        if (difficulty == null || completedAt == null
                || ranking == null || duration == null) {
            throw new IllegalArgumentException(
                    "Game history data cannot be null.");
        }

        if (ranking.size() < 2 || ranking.size() > 4) {
            throw new IllegalArgumentException(
                    "A game must contain 2 to 4 players.");
        }

        for (String name : ranking) {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException(
                        "Player name cannot be empty.");
            }
        }

        if (duration.isNegative()) {
            throw new IllegalArgumentException(
                    "Game duration cannot be negative.");
        }

        ranking = List.copyOf(ranking);

        completedAt = completedAt.withNano(0);
        duration = duration.truncatedTo(ChronoUnit.SECONDS);
    }

    /**
     * Creates a history record from an existing game result.
     */
    public static GameHistoryRecord fromResult(
            long gameId,
            GameResult result,
            ZoneId zoneId) {

        if (result == null || zoneId == null) {
            throw new IllegalArgumentException(
                    "Game result and time zone are required.");
        }

        List<String> playerNames = result.ranking()
                .stream()
                .map(GameSetup.PlayerEntry::name)
                .toList();

        return new GameHistoryRecord(
                gameId,
                result.difficulty(),
                LocalDateTime.ofInstant(
                        result.completedAt(), zoneId),
                playerNames,
                result.duration());
    }

    /**
     * Returns the player name for the requested position.
     * Unused positions are returned as empty strings.
     */
    public String playerNameAt(int position) {

        if (position < 1 || position > 4) {
            throw new IllegalArgumentException(
                    "Position must be between 1 and 4.");
        }

        if (position > ranking.size()) {
            return "";
        }

        return ranking.get(position - 1);
    }
}