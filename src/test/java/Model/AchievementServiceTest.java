
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import Model.AchievementService.Achievement;
import Model.AchievementService.AchievementProgress;
import Model.AchievementService.PlayerAchievements;

/**
 * Achievement and XP system tests.
 *
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class AchievementServiceTest {

    private static GameHistoryRecord game(
            long id,
            GameDifficulty difficulty,
            String... players) {

        return new GameHistoryRecord(
                id,
                difficulty,
                LocalDateTime.of(2026, 12, 1, 10, 0)
                        .plusMinutes(id),
                List.of(players),
                Duration.ofMinutes(10));
    }

    private static PlayerAchievements player(
            List<GameHistoryRecord> history,
            String name) {

        return AchievementService.calculate(history)
                .stream()
                .filter(p -> p.name()
                        .equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow();
    }

    private static AchievementProgress achievement(
            PlayerAchievements player,
            Achievement achievement) {

        return player.achievements()
                .stream()
                .filter(a -> a.achievement() == achievement)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void ach01EmptyHistoryReturnsEmptyList() {

        assertTrue(
                AchievementService.calculate(
                        List.of()).isEmpty());
    }

    @Test
    void ach02FirstVictoryUnlocksAchievement() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"));

        var yara = player(history, "Yara");

        assertEquals(150L, yara.totalXp());
        assertEquals(1L, yara.level());
        assertEquals(1, yara.currentWinStreak());
        assertEquals(1, yara.longestWinStreak());
        assertEquals(1L, yara.unlockedCount());

        assertTrue(achievement(yara,
                Achievement.FIRST_VICTORY).unlocked());
    }

    @Test
    void ach03PlayerWithoutWinsStillEarnsXp() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Nay", "Yara"));

        var yara = player(history, "Yara");

        assertEquals(50L, yara.totalXp());
        assertEquals(1L, yara.level());
        assertEquals(0, yara.currentWinStreak());
        assertEquals(0L, yara.unlockedCount());

        assertFalse(achievement(yara,
                Achievement.FIRST_VICTORY).unlocked());
    }

    @Test
    void ach04HardVictoryAwardsBonusXp() {

        var history = List.of(
                game(1, GameDifficulty.HARD,
                        "Yara", "Nay"));

        var yara = player(history, "Yara");

        assertEquals(200L, yara.totalXp());

        assertTrue(achievement(yara,
                Achievement.HARD_MODE_HERO).unlocked());

        assertEquals(2L, yara.unlockedCount());
    }

    @Test
    void ach05ExactLevelThreshold() {

        var history = List.of(
                game(1, GameDifficulty.HARD,
                        "Yara", "Nay"),

                game(2, GameDifficulty.EASY,
                        "Nay", "Yara"));

        var yara = player(history, "Yara");

        assertEquals(250L, yara.totalXp());
        assertEquals(2L, yara.level());
        assertEquals(0L, yara.xpInCurrentLevel());
        assertEquals(250L, yara.xpToNextLevel());
        assertEquals(0.0, yara.levelProgress(), 0.001);
    }

    @Test
    void ach06WinsAtEveryDifficultyUnlockAllRounder() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(2, GameDifficulty.MEDIUM,
                        "Yara", "Nay"),

                game(3, GameDifficulty.HARD,
                        "Yara", "Nay"));

        var yara = player(history, "Yara");

        assertEquals(500L, yara.totalXp());
        assertEquals(3L, yara.level());
        assertEquals("Ludo Explorer", yara.levelTitle());

        assertTrue(achievement(yara,
                Achievement.ALL_ROUNDER).unlocked());

        assertEquals(3, achievement(yara,
                Achievement.ALL_ROUNDER).current());
    }

    @Test
    void ach07PlayingEveryDifficultyIsNotEnough() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(2, GameDifficulty.MEDIUM,
                        "Nay", "Yara"),

                game(3, GameDifficulty.HARD,
                        "Nay", "Yara"));

        var yara = player(history, "Yara");

        assertFalse(achievement(yara,
                Achievement.ALL_ROUNDER).unlocked());

        assertEquals(1, achievement(yara,
                Achievement.ALL_ROUNDER).current());

        assertTrue(achievement(yara,
                Achievement.RISING_STAR).unlocked());
    }

    @Test
    void ach08ThreeConsecutiveWinsUnlockHatTrick() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(2, GameDifficulty.EASY,
                        "Yara", "Dania"),

                game(3, GameDifficulty.MEDIUM,
                        "Yara", "Marwa"));

        var yara = player(history, "Yara");

        assertEquals(3, yara.currentWinStreak());
        assertEquals(3, yara.longestWinStreak());

        assertTrue(achievement(yara,
                Achievement.HAT_TRICK).unlocked());

        assertFalse(achievement(yara,
                Achievement.PERFECT_PLAYER).unlocked());
    }

    @Test
    void ach09LossResetsCurrentStreakButKeepsRecord() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(2, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(3, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(4, GameDifficulty.EASY,
                        "Nay", "Yara"));

        var yara = player(history, "Yara");

        assertEquals(0, yara.currentWinStreak());
        assertEquals(3, yara.longestWinStreak());

        assertTrue(achievement(yara,
                Achievement.HAT_TRICK).unlocked());
    }

    @Test
    void ach10UnrelatedGamesDoNotBreakStreak() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(2, GameDifficulty.EASY,
                        "Dania", "Marwa"),

                game(3, GameDifficulty.MEDIUM,
                        "Yara", "Nay"));

        var yara = player(history, "Yara");

        assertEquals(2, yara.currentWinStreak());
        assertEquals(2, yara.longestWinStreak());
        assertEquals(300L, yara.totalXp());
    }

    @Test
    void ach11HistoryIsProcessedChronologically() {

        var history = List.of(
                game(4, GameDifficulty.EASY,
                        "Nay", "Yara"),

                game(2, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"),

                game(3, GameDifficulty.EASY,
                        "Yara", "Nay"));

        var yara = player(history, "Yara");

        assertEquals(0, yara.currentWinStreak());
        assertEquals(3, yara.longestWinStreak());

        assertTrue(achievement(yara,
                Achievement.HAT_TRICK).unlocked());
    }

    @Test
    void ach12AdvancedAchievementsUnlockCorrectly() {

        List<GameHistoryRecord> history =
                new ArrayList<>();

        for (int i = 1; i <= 25; i++) {

            history.add(game(
                    i,
                    GameDifficulty.EASY,
                    "Yara", "Nay"));
        }

        for (int i = 26; i <= 50; i++) {

            history.add(game(
                    i,
                    GameDifficulty.EASY,
                    "Nay", "Yara"));
        }

        var yara = player(history, "Yara");

        assertEquals(5000L, yara.totalXp());
        assertEquals(21L, yara.level());
        assertEquals("Giraffes Legend", yara.levelTitle());

        assertTrue(achievement(yara,
                Achievement.CHAMPION).unlocked());

        assertTrue(achievement(yara,
                Achievement.GRAND_MASTER).unlocked());

        assertTrue(achievement(yara,
                Achievement.LUDO_LEGEND).unlocked());

        assertTrue(achievement(yara,
                Achievement.PERFECT_PLAYER).unlocked());

        assertEquals(25, yara.longestWinStreak());
        assertEquals(0, yara.currentWinStreak());

        assertEquals(7L, yara.unlockedCount());
    }

    @Test
    void ach13DuplicateNamesDoNotAwardExtraXp() {

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        " Yara ", "YARA", "Nay"),

                game(2, GameDifficulty.MEDIUM,
                        "Nay", "yara"));

        var results =
                AchievementService.calculate(history);

        var yara = player(history, "Yara");

        assertEquals(2, results.size());
        assertEquals(200L, yara.totalXp());
        assertEquals(0, yara.currentWinStreak());
        assertEquals(1, yara.longestWinStreak());

        assertEquals(2, achievement(yara,
                Achievement.RISING_STAR).current());
    }

    @Test
    void ach14ProgressIsBoundedAndResultsAreImmutable() {

        var negative = new AchievementProgress(
                Achievement.CHAMPION, -5);

        assertEquals(0, negative.current());
        assertEquals(0.0, negative.progress(), 0.001);
        assertFalse(negative.unlocked());

        var excessive = new AchievementProgress(
                Achievement.CHAMPION, 100);

        assertEquals(10, excessive.current());
        assertEquals(1.0, excessive.progress(), 0.001);
        assertTrue(excessive.unlocked());

        var history = List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Nay"));

        var results =
                AchievementService.calculate(history);

        assertThrows(
                UnsupportedOperationException.class,
                results::clear);

        assertThrows(
                UnsupportedOperationException.class,
                () -> results.get(0)
                        .achievements().clear());
    }
}
