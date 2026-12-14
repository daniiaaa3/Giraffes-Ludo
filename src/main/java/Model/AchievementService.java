
package Model;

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

/**
 * Calculates achievements and experience points
 * from completed game history.
 *
 * MVC Component: Model
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public final class AchievementService {

    public static final int GAME_XP = 50;
    public static final int WIN_XP = 100;
    public static final int HARD_WIN_XP = 50;
    public static final int XP_PER_LEVEL = 250;

    private AchievementService() {
    }

    public enum Achievement {

        FIRST_VICTORY(
                "First Victory",
                "Win your first game", 1),

        RISING_STAR(
                "Rising Star",
                "Complete 3 games", 3),

        HARD_MODE_HERO(
                "Hard Mode Hero",
                "Win a Hard game", 1),

        CHAMPION(
                "Champion",
                "Win 10 games", 10),

        LUDO_LEGEND(
                "Ludo Legend",
                "Complete 50 games", 50),

        HAT_TRICK(
                "Hat Trick",
                "Win 3 consecutive games", 3),

        PERFECT_PLAYER(
                "Perfect Player",
                "Win 5 consecutive games", 5),

        ALL_ROUNDER(
                "All-Rounder",
                "Win at every difficulty", 3),

        GRAND_MASTER(
                "Grand Master",
                "Win 25 games", 25);

        private final String title;
        private final String description;
        private final int target;

        Achievement(
                String title,
                String description,
                int target) {

            this.title = title;
            this.description = description;
            this.target = target;
        }

        public String getTitle() {
            return title;
        }

        public String getDescription() {
            return description;
        }

        public int getTarget() {
            return target;
        }
    }

    public record AchievementProgress(
            Achievement achievement,
            int current) {

        public AchievementProgress {

            Objects.requireNonNull(achievement);

            current = Math.max(0,
                    Math.min(current,
                            achievement.getTarget()));
        }

        public boolean unlocked() {

            return current >= achievement.getTarget();
        }

        public double progress() {

            return (double) current
                    / achievement.getTarget();
        }
    }

    public record PlayerAchievements(
            String name,
            long totalXp,
            int currentWinStreak,
            int longestWinStreak,
            List<AchievementProgress> achievements) {

        public PlayerAchievements {

            Objects.requireNonNull(name);

            achievements = List.copyOf(achievements);
        }

        public long level() {

            return totalXp / XP_PER_LEVEL + 1;
        }

        public long xpInCurrentLevel() {

            return totalXp % XP_PER_LEVEL;
        }

        public long xpToNextLevel() {

            return XP_PER_LEVEL - xpInCurrentLevel();
        }

        public double levelProgress() {

            return (double) xpInCurrentLevel()
                    / XP_PER_LEVEL;
        }

        public long unlockedCount() {

            return achievements.stream()
                    .filter(AchievementProgress::unlocked)
                    .count();
        }

        public String levelTitle() {

            long level = level();

            if (level >= 20) {
                return "Giraffes Legend";
            }

            if (level >= 10) {
                return "Ludo Master";
            }

            if (level >= 5) {
                return "Ludo Champion";
            }

            if (level >= 3) {
                return "Ludo Explorer";
            }

            return "Ludo Beginner";
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final class Streak {

        private int current;
        private int longest;

        private void add(boolean victory) {

            if (victory) {

                current++;
                longest = Math.max(longest, current);

            } else {

                current = 0;
            }
        }
    }

    public static List<PlayerAchievements> calculate(
            List<GameHistoryRecord> history) {

        Objects.requireNonNull(history);

        List<GameHistoryRecord> orderedHistory =
                history.stream()
                        .sorted(
                                Comparator.comparing(
                                        GameHistoryRecord::completedAt)
                                .thenComparingLong(
                                        GameHistoryRecord::gameId))
                        .toList();

        Map<String, Streak> streaks = new HashMap<>();

        for (GameHistoryRecord game : orderedHistory) {

            Set<String> seen = new HashSet<>();

            for (int i = 0; i < game.ranking().size(); i++) {

                String key = normalize(
                        game.ranking().get(i));

                if (!seen.add(key)) {
                    continue;
                }

                Streak streak = streaks.computeIfAbsent(
                        key, ignored -> new Streak());

                streak.add(i == 0);
            }
        }

        List<PlayerStats> statistics =
                PlayerStatisticsService.calculate(history);

        List<PlayerAchievements> results =
                new ArrayList<>();

        for (PlayerStats stats : statistics) {

            Streak streak = streaks.getOrDefault(
                    normalize(stats.name()), new Streak());

            long xp =
                    (long) stats.gamesPlayed() * GAME_XP
                    + (long) stats.wins() * WIN_XP
                    + (long) stats.winsAt(
                            GameDifficulty.HARD) * HARD_WIN_XP;

            int difficultyWins = 0;

            for (GameDifficulty difficulty
                    : GameDifficulty.values()) {

                if (stats.winsAt(difficulty) > 0) {
                    difficultyWins++;
                }
            }

            List<AchievementProgress> progress = List.of(

                    new AchievementProgress(
                            Achievement.FIRST_VICTORY,
                            stats.wins()),

                    new AchievementProgress(
                            Achievement.RISING_STAR,
                            stats.gamesPlayed()),

                    new AchievementProgress(
                            Achievement.HARD_MODE_HERO,
                            stats.winsAt(GameDifficulty.HARD)),

                    new AchievementProgress(
                            Achievement.CHAMPION,
                            stats.wins()),

                    new AchievementProgress(
                            Achievement.LUDO_LEGEND,
                            stats.gamesPlayed()),

                    new AchievementProgress(
                            Achievement.HAT_TRICK,
                            streak.longest),

                    new AchievementProgress(
                            Achievement.PERFECT_PLAYER,
                            streak.longest),

                    new AchievementProgress(
                            Achievement.ALL_ROUNDER,
                            difficultyWins),

                    new AchievementProgress(
                            Achievement.GRAND_MASTER,
                            stats.wins())
            );

            results.add(new PlayerAchievements(
                    stats.name(),
                    xp,
                    streak.current,
                    streak.longest,
                    progress));
        }

        return List.copyOf(results);
    }

    private static String normalize(String name) {

        return name.trim()
                .toLowerCase(Locale.ROOT);
    }
}
