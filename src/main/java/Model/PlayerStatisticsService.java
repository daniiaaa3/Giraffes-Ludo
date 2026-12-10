package Model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Calculates player statistics from completed game history.
 *
 * MVC Component: Model
 * Enhancement: Leaderboard and Player Statistics
 * Iteration: 3
 * Developer: Yara Jaber
 */
public final class PlayerStatisticsService {

    private PlayerStatisticsService() {
    }

    /**
     * Immutable statistics for an individual player.
     */
    public record PlayerStats(
            String name,
            int gamesPlayed,
            int wins,
            int podiumFinishes,
            double averagePosition,
            Map<GameDifficulty, Integer> gamesByDifficulty,
            Map<GameDifficulty, Integer> winsByDifficulty) {

        public PlayerStats {

            gamesByDifficulty =
                    Map.copyOf(gamesByDifficulty);

            winsByDifficulty =
                    Map.copyOf(winsByDifficulty);
        }

        public int losses() {
            return gamesPlayed - wins;
        }

        public double winRate() {

            if (gamesPlayed == 0) {
                return 0.0;
            }

            return wins * 100.0 / gamesPlayed;
        }

        public int gamesAt(GameDifficulty difficulty) {

            return gamesByDifficulty.getOrDefault(
                    difficulty, 0);
        }

        public int winsAt(GameDifficulty difficulty) {

            return winsByDifficulty.getOrDefault(
                    difficulty, 0);
        }
    }

    /**
     * Accumulates statistics before creating immutable results.
     */
    private static final class Accumulator {

        private final String name;

        private int gamesPlayed;
        private int wins;
        private int podiumFinishes;
        private long totalPositions;

        private final Map<GameDifficulty, Integer>
                gamesByDifficulty =
                new EnumMap<>(GameDifficulty.class);

        private final Map<GameDifficulty, Integer>
                winsByDifficulty =
                new EnumMap<>(GameDifficulty.class);

        private Accumulator(String name) {
            this.name = name;
        }

        private void addResult(
                int position,
                GameDifficulty difficulty) {

            gamesPlayed++;

            totalPositions += position;

            gamesByDifficulty.merge(
                    difficulty, 1, Integer::sum);

            if (position == 1) {

                wins++;

                winsByDifficulty.merge(
                        difficulty, 1, Integer::sum);
            }

            if (position <= 3) {
                podiumFinishes++;
            }
        }

        private PlayerStats toStatistics() {

            double average = gamesPlayed == 0
                    ? 0.0
                    : (double) totalPositions / gamesPlayed;

            return new PlayerStats(
                    name,
                    gamesPlayed,
                    wins,
                    podiumFinishes,
                    average,
                    gamesByDifficulty,
                    winsByDifficulty);
        }
    }

    /**
     * Builds the leaderboard from completed games.
     *
     * Ranking priority:
     * 1. Most wins.
     * 2. Highest win rate.
     * 3. Best average finishing position.
     * 4. Player name.
     */
    public static List<PlayerStats> calculate(
            List<GameHistoryRecord> history) {

        Objects.requireNonNull(history);

        Map<String, Accumulator> players =
                new HashMap<>();

        for (GameHistoryRecord game : history) {

            Set<String> countedPlayers =
                    new HashSet<>();

            List<String> ranking = game.ranking();

            for (int i = 0; i < ranking.size(); i++) {

                String name = ranking.get(i).trim();

                String key = normalize(name);

                // Prevent duplicate counting of the same
                // player within a single history record.
                if (!countedPlayers.add(key)) {
                    continue;
                }

                Accumulator player =
                        players.computeIfAbsent(
                                key,
                                ignored -> new Accumulator(name));

                player.addResult(
                        i + 1,
                        game.difficulty());
            }
        }

        List<PlayerStats> leaderboard =
                new ArrayList<>();

        for (Accumulator player : players.values()) {

            leaderboard.add(
                    player.toStatistics());
        }

        leaderboard.sort(
                Comparator
                        .comparingInt(PlayerStats::wins)
                        .reversed()
                        .thenComparing(
                                Comparator
                                        .comparingDouble(
                                                PlayerStats::winRate)
                                        .reversed())
                        .thenComparingDouble(
                                PlayerStats::averagePosition)
                        .thenComparing(
                                PlayerStats::name,
                                String.CASE_INSENSITIVE_ORDER)
        );

        return List.copyOf(leaderboard);
    }

    private static String normalize(String name) {

        return name.trim()
                .toLowerCase(Locale.ROOT);
    }
}