package Model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import Model.PlayerStatisticsService.PlayerStats;

/** Read-only personal profiles derived from completed games. Iteration 3 bonus. Developer: Yara Jaber. */
public final class PlayerProfileService {
    private PlayerProfileService() {}
    public static final int RECENT_LIMIT = 5;

    public record PersonalMatch(long gameId, GameDifficulty difficulty,
            LocalDateTime completedAt, int position, int playerCount, Duration duration) {}

    public record PlayerProfile(int rank, PlayerStats stats, List<PersonalMatch> recentMatches) {
        public PlayerProfile {
            Objects.requireNonNull(stats);
            recentMatches = List.copyOf(recentMatches);
        }
        @Override public String toString() { return stats.name(); }
    }

    public static List<PlayerProfile> calculate(List<GameHistoryRecord> history) {
        Objects.requireNonNull(history);
        List<PlayerStats> rankings = PlayerStatisticsService.calculate(history);
        List<GameHistoryRecord> newestFirst = history.stream()
                .sorted(Comparator.comparing(GameHistoryRecord::completedAt)
                        .thenComparingLong(GameHistoryRecord::gameId).reversed()).toList();
        Map<String, List<PersonalMatch>> recent = new HashMap<>();
        for (GameHistoryRecord game : newestFirst) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < game.ranking().size(); i++) {
                String key = normalize(game.ranking().get(i));
                if (!seen.add(key)) continue;
                List<PersonalMatch> matches = recent.computeIfAbsent(key, k -> new ArrayList<>());
                if (matches.size() < RECENT_LIMIT) {
                    matches.add(new PersonalMatch(game.gameId(), game.difficulty(),
                            game.completedAt(), i + 1, game.ranking().size(), game.duration()));
                }
            }
        }
        List<PlayerProfile> profiles = new ArrayList<>();
        for (int i = 0; i < rankings.size(); i++) {
            PlayerStats stats = rankings.get(i);
            profiles.add(new PlayerProfile(i + 1, stats,
                    recent.getOrDefault(normalize(stats.name()), List.of())));
        }
        return List.copyOf(profiles);
    }

    private static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
