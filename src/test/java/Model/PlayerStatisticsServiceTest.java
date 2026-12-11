package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import Model.PlayerStatisticsService.PlayerStats;

/**
 * Unit tests for leaderboard calculations.
 *
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class PlayerStatisticsServiceTest {

    private GameHistoryRecord game(
            long id,
            GameDifficulty difficulty,
            String... ranking) {

        return new GameHistoryRecord(
                id,
                difficulty,
                LocalDateTime.of(
                        2026, 12, 10, 10, 0),
                List.of(ranking),
                Duration.ofMinutes(15));
    }

    private PlayerStats find(
            List<PlayerStats> statistics,
            String name) {

        return statistics.stream()
                .filter(player ->
                        player.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow();
    }

    // PS-01
    @Test
    void emptyHistoryReturnsEmptyLeaderboard() {

        assertTrue(
                PlayerStatisticsService.calculate(
                        List.of()).isEmpty());
    }

    // PS-02
    @Test
    void countsGamesAndWinsCorrectly() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Nay"),
                        game(2, GameDifficulty.HARD,
                                "Yara", "Nay"),
                        game(3, GameDifficulty.MEDIUM,
                                "Nay", "Yara")
                ));

        PlayerStats yara = find(stats, "Yara");

        assertEquals(3, yara.gamesPlayed());
        assertEquals(2, yara.wins());
        assertEquals(1, yara.losses());
    }

    // PS-03
    @Test
    void calculatesWinRateCorrectly() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Nay"),
                        game(2, GameDifficulty.HARD,
                                "Nay", "Yara")
                ));

        assertEquals(
                50.0,
                find(stats, "Yara").winRate(),
                0.001);
    }

    // PS-04
    @Test
    void playerWithMostWinsRanksFirst() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Nay", "Yara"),
                        game(2, GameDifficulty.HARD,
                                "Yara", "Nay"),
                        game(3, GameDifficulty.MEDIUM,
                                "Yara", "Nay")
                ));

        assertEquals(
                "Yara",
                stats.get(0).name());
    }

    // PS-05
    @Test
    void winRateBreaksEqualWinsTie() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Marwa"),
                        game(2, GameDifficulty.HARD,
                                "Nay", "Dania"),
                        game(3, GameDifficulty.MEDIUM,
                                "Nay", "Yara"),
                        game(4, GameDifficulty.EASY,
                                "Yara", "Marwa"),
                        game(5, GameDifficulty.HARD,
                                "Dania", "Nay")
                ));

        assertEquals(2, find(stats, "Yara").wins());
        assertEquals(2, find(stats, "Nay").wins());

        // Both have 2 wins from 3 games.
        assertEquals(
                find(stats, "Yara").winRate(),
                find(stats, "Nay").winRate(),
                0.001);

        // An additional loss lowers Nay's win rate.
        stats = PlayerStatisticsService.calculate(List.of(
                game(1, GameDifficulty.EASY,
                        "Yara", "Marwa"),
                game(2, GameDifficulty.HARD,
                        "Nay", "Dania"),
                game(3, GameDifficulty.EASY,
                        "Marwa", "Nay")
        ));

        assertEquals("Yara", stats.get(0).name());
    }

    // PS-06
    @Test
    void combinesNamesIgnoringCase() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Nay"),
                        game(2, GameDifficulty.HARD,
                                "yara", "NAY")
                ));

        assertEquals(2, stats.size());

        assertEquals(
                2,
                find(stats, "Yara").wins());
    }

    // PS-07
    @Test
    void calculatesStatisticsByDifficulty() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Nay"),
                        game(2, GameDifficulty.HARD,
                                "Yara", "Nay"),
                        game(3, GameDifficulty.HARD,
                                "Nay", "Yara")
                ));

        PlayerStats yara = find(stats, "Yara");

        assertEquals(1, yara.gamesAt(GameDifficulty.EASY));
        assertEquals(2, yara.gamesAt(GameDifficulty.HARD));

        assertEquals(1, yara.winsAt(GameDifficulty.EASY));
        assertEquals(1, yara.winsAt(GameDifficulty.HARD));

        assertEquals(0, yara.winsAt(GameDifficulty.MEDIUM));
    }

    // PS-08
    @Test
    void calculatesAveragePositionAndPodiums() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.HARD,
                                "Yara", "Nay", "Dania", "Marwa"),
                        game(2, GameDifficulty.HARD,
                                "Nay", "Dania", "Marwa", "Yara")
                ));

        PlayerStats yara = find(stats, "Yara");

        assertEquals(
                2.5,
                yara.averagePosition(),
                0.001);

        assertEquals(1, yara.podiumFinishes());
    }

    // PS-09
    @Test
    void supportsPlayersWithoutVictories() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.HARD,
                                "Yara", "Nay", "Dania", "Marwa")
                ));

        PlayerStats marwa = find(stats, "Marwa");

        assertEquals(0, marwa.wins());
        assertEquals(0.0, marwa.winRate(), 0.001);
        assertEquals(1, marwa.losses());
        assertEquals(4.0, marwa.averagePosition(), 0.001);
        assertEquals(0, marwa.podiumFinishes());
    }

    // PS-10
    @Test
    void resultsAreImmutable() {

        List<PlayerStats> stats =
                PlayerStatisticsService.calculate(List.of(
                        game(1, GameDifficulty.EASY,
                                "Yara", "Nay")
                ));

        assertThrows(
                UnsupportedOperationException.class,
                () -> stats.clear());

        assertThrows(
                UnsupportedOperationException.class,
                () -> stats.get(0)
                        .winsByDifficulty()
                        .put(GameDifficulty.HARD, 10));
    }
}