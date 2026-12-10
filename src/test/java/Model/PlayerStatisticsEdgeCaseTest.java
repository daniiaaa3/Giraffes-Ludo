package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import Model.PlayerStatisticsService.PlayerStats;

/**
 * Edge cases for cumulative player statistics and ranking.
 * Iteration 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class PlayerStatisticsEdgeCaseTest {

    private static GameHistoryRecord game(long id, String... ranking) {
        return new GameHistoryRecord(id, GameDifficulty.EASY,
                LocalDateTime.of(2026, 12, 10, 10, 0),
                List.of(ranking), Duration.ofMinutes(10));
    }

    private static PlayerStats find(List<PlayerStats> stats, String name) {
        return stats.stream()
                .filter(p -> p.name().equalsIgnoreCase(name))
                .findFirst().orElseThrow();
    }

    // PSEC-01
    @Test
    void higherWinRateBreaksEqualWinsTie() {
        var stats = PlayerStatisticsService.calculate(List.of(
                game(1, "Zara", "Dania"),
                game(2, "Nay", "Marwa"),
                game(3, "Dania", "Nay")));

        assertEquals(1, find(stats, "Zara").wins());
        assertEquals(1, find(stats, "Nay").wins());
        assertEquals(100.0, find(stats, "Zara").winRate(), 0.001);
        assertEquals(50.0, find(stats, "Nay").winRate(), 0.001);
        assertEquals("Zara", stats.get(0).name());
    }

    // PSEC-02
    @Test
    void averagePositionBreaksEqualWinsAndWinRateTie() {
        var stats = PlayerStatisticsService.calculate(List.of(
                game(1, "Ari", "Zara", "Dania"),
                game(2, "Zara", "Dania", "Ari")));

        assertEquals(1, find(stats, "Ari").wins());
        assertEquals(1, find(stats, "Zara").wins());
        assertEquals(50.0, find(stats, "Ari").winRate(), 0.001);
        assertEquals(50.0, find(stats, "Zara").winRate(), 0.001);
        assertEquals(2.0, find(stats, "Ari").averagePosition(), 0.001);
        assertEquals(1.5, find(stats, "Zara").averagePosition(), 0.001);
        assertEquals("Zara", stats.get(0).name());
    }

    // PSEC-03
    @Test
    void completeTieIsResolvedAlphabetically() {
        var first = game(1, "Nay", "Dania");
        var second = game(2, "Dania", "Nay");
        var stats = PlayerStatisticsService.calculate(List.of(first, second));
        var reversed = PlayerStatisticsService.calculate(List.of(second, first));

        assertEquals(List.of("Dania", "Nay"),
                stats.stream().map(PlayerStats::name).toList());
        assertEquals(stats, reversed);
    }

    // PSEC-04
    @Test
    void trimsNamesAndMergesCaseVariants() {
        var stats = PlayerStatisticsService.calculate(List.of(
                game(1, "  Yara  ", "Nay"),
                game(2, "YARA", "Nay"),
                game(3, "Nay", "yara")));

        assertEquals(2, stats.size());
        var yara = find(stats, "Yara");
        assertEquals("Yara", yara.name());
        assertEquals(3, yara.gamesPlayed());
        assertEquals(2, yara.wins());
    }

    // PSEC-05
    @Test
    void supportsArabicAndHebrewPlayerNames() {
        var stats = PlayerStatisticsService.calculate(List.of(
                game(1, "يارا", "נאי"),
                game(2, "נאי", "يارا")));

        assertEquals(2, stats.size());
        assertEquals(1, find(stats, "يارا").wins());
        assertEquals(1, find(stats, "נאי").wins());
        assertEquals(50.0, find(stats, "يارا").winRate(), 0.001);
    }

    // PSEC-06
    @Test
    void duplicateNameWithinMalformedRecordIsCountedOnce() {
        // Defensive case: regular game setup rejects duplicate names.
        var stats = PlayerStatisticsService.calculate(List.of(
                game(1, "Yara", "yara", "Nay")));

        assertEquals(2, stats.size());
        assertEquals(1, find(stats, "Yara").gamesPlayed());
        assertEquals(1, find(stats, "Yara").wins());
        assertEquals(1, find(stats, "Yara").podiumFinishes());
        assertEquals(1, find(stats, "Nay").gamesPlayed());
    }

    // PSEC-07
    @Test
    void largeHistoryProducesAccurateTotals() {
        List<GameHistoryRecord> games = new ArrayList<>();
        for (int i = 1; i <= 10_000; i++) {
            games.add(i % 2 == 0
                    ? game(i, "Yara", "Nay")
                    : game(i, "Nay", "Yara"));
        }
        var stats = PlayerStatisticsService.calculate(games);

        assertEquals(2, stats.size());
        for (PlayerStats player : stats) {
            assertEquals(10_000, player.gamesPlayed());
            assertEquals(5_000, player.wins());
            assertEquals(5_000, player.losses());
            assertEquals(10_000, player.podiumFinishes());
            assertEquals(50.0, player.winRate(), 0.001);
            assertEquals(1.5, player.averagePosition(), 0.001);
            assertEquals(10_000, player.gamesAt(GameDifficulty.EASY));
            assertEquals(5_000, player.winsAt(GameDifficulty.EASY));
        }
    }

    // PSEC-08
    @Test
    void zeroGamesNeverDividesByZero() {
        PlayerStats newcomer = new PlayerStats("New player", 0, 0, 0,
                0.0, Map.of(), Map.of());

        assertEquals(0.0, newcomer.winRate(), 0.001);
        assertEquals(0, newcomer.losses());
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            assertEquals(0, newcomer.gamesAt(difficulty));
            assertEquals(0, newcomer.winsAt(difficulty));
        }
    }
}
