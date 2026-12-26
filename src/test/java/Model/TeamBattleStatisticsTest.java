package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.TeamBattleHistoryRecord.PlayerResult;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleRules.TeamId;
import org.junit.jupiter.api.Test;

class TeamBattleStatisticsTest {
    private static final Instant END = Instant.parse("2026-12-26T10:00:00Z");

    private static TeamBattleHistoryRecord match(String a, String a1, String a2,
            String b, String b1, String b2, TeamId winner, GameDifficulty difficulty,
            int losingFirst, int losingSecond, int minutes, int day) {
        boolean wonA = winner == TeamId.A;
        return new TeamBattleHistoryRecord(UUID.randomUUID(), difficulty, TurnTimerOption.SECONDS_60,
                Duration.ofMinutes(minutes), END.plusSeconds(day * 86400L),
                new TeamResult(TeamId.A, a, List.of(
                        new PlayerResult(a1, PlayerColor.RED, PlayerAvatar.GIRAFFE, wonA ? 4 : losingFirst),
                        new PlayerResult(a2, PlayerColor.YELLOW, PlayerAvatar.PANDA, wonA ? 4 : losingSecond))),
                new TeamResult(TeamId.B, b, List.of(
                        new PlayerResult(b1, PlayerColor.BLUE, PlayerAvatar.LION, wonA ? losingFirst : 4),
                        new PlayerResult(b2, PlayerColor.GREEN, PlayerAvatar.ELEPHANT, wonA ? losingSecond : 4))),
                winner);
    }

    private static TeamBattleHistoryRecord match(TeamId winner, GameDifficulty difficulty,
            int minutes, int day) {
        return match("Lions", "Yara", "Nay", "Giraffes", "Dania", "Marwa",
                winner, difficulty, 2, 3, minutes, day);
    }

    private static TeamBattleStatistics.Standing standing(TeamBattleStatistics.Summary summary, String name) {
        return summary.standings().stream().filter(t -> t.teamName().equals(name)).findFirst().orElseThrow();
    }

    @Test void emptyHistoryHasNoTeamsOrDivisionByZero() {
        var summary = TeamBattleStatistics.calculate(List.of(), null);
        assertEquals(0, summary.matches());
        assertEquals(0, summary.teams());
        assertEquals(Duration.ZERO, summary.averageDuration());
        for (var level : GameDifficulty.values()) assertEquals(0, summary.matchesAt(level));
    }

    @Test void totalsWinRatePiecesAndAverageDurationAreCalculatedFromCompletedMatches() {
        var summary = TeamBattleStatistics.calculate(List.of(
                match(TeamId.A, GameDifficulty.EASY, 12, 0),
                match(TeamId.A, GameDifficulty.HARD, 18, 1),
                match(TeamId.B, GameDifficulty.HARD, 30, 2)), null);
        assertEquals(3, summary.matches());
        assertEquals(2, summary.teams());
        assertEquals(Duration.ofMinutes(20), summary.averageDuration());
        var lions = standing(summary, "Lions");
        assertEquals(3, lions.matches());
        assertEquals(2, lions.wins());
        assertEquals(1, lions.losses());
        assertEquals(2.0 / 3, lions.winRate(), 0.0001);
        assertEquals(7.0, lions.averagePiecesHome(), 0.0001);
        assertEquals(Duration.ofMinutes(20), lions.averageDuration());
        assertEquals(1, lions.rank());
        var giraffes = standing(summary, "Giraffes");
        assertEquals(1, giraffes.wins());
        assertEquals(6.0, giraffes.averagePiecesHome(), 0.0001);
        assertEquals(2, giraffes.rank());
    }

    @Test void difficultyFilterRecalculatesAllMetricsAndRankings() {
        var matches = List.of(match(TeamId.A, GameDifficulty.EASY, 10, 0),
                match(TeamId.B, GameDifficulty.HARD, 20, 1),
                match(TeamId.B, GameDifficulty.HARD, 40, 2));
        var hard = TeamBattleStatistics.calculate(matches, GameDifficulty.HARD);
        assertEquals(2, hard.matches());
        assertEquals(2, hard.matchesAt(GameDifficulty.HARD));
        assertEquals(0, hard.matchesAt(GameDifficulty.EASY));
        assertEquals(Duration.ofMinutes(30), hard.averageDuration());
        assertEquals("Giraffes", hard.standings().get(0).teamName());
        assertEquals(1.0, hard.standings().get(0).winRate(), 0.0001);
        assertEquals(0, TeamBattleStatistics.calculate(matches, GameDifficulty.MEDIUM).teams());
    }

    @Test void teamIdentitySurvivesCaseWhitespaceSeatAndColorChanges() {
        var first = match(TeamId.A, GameDifficulty.EASY, 10, 0);
        var rematch = match("giraffes", "Marwa", "Dania", " LIONS ", "nay", "yara",
                TeamId.B, GameDifficulty.MEDIUM, 1, 2, 20, 1);
        var result = TeamBattleStatistics.calculate(List.of(rematch, first), null);
        assertEquals(2, result.teams());
        assertEquals(2, standing(result, "LIONS").wins());
        assertEquals(2, standing(result, "LIONS").matches());
        assertEquals(PlayerColor.BLUE, standing(result, "LIONS").members().get(0).color());
        assertEquals("nay", standing(result, "LIONS").members().get(0).name());
    }

    @Test void sameNameWithDifferentLineupAndNewTeamNameWithSameLineupAreSeparate() {
        var first = match(TeamId.A, GameDifficulty.EASY, 10, 0);
        var second = match("Lions", "Yara", "Rana", "Giraffes", "Dania", "Marwa",
                TeamId.A, GameDifficulty.EASY, 1, 2, 10, 1);
        var third = match("Tigers", "Yara", "Nay", "Giraffes", "Dania", "Marwa",
                TeamId.B, GameDifficulty.EASY, 1, 2, 10, 2);
        var result = TeamBattleStatistics.calculate(List.of(first, second, third), null);
        assertEquals(4, result.teams());
        assertEquals(2, result.standings().stream().filter(t -> t.teamName().equals("Lions")).count());
        assertTrue(result.standings().stream().filter(t -> t.teamName().equals("Lions"))
                .allMatch(t -> t.matches() == 1));
        assertEquals(3, standing(result, "Giraffes").matches());
    }

    @Test void winsArePrimaryRankingCriterionThenWinRate() {
        var matches = List.of(
                match(TeamId.A, GameDifficulty.EASY, 10, 0),
                match(TeamId.B, GameDifficulty.EASY, 10, 1),
                match(TeamId.A, GameDifficulty.EASY, 10, 2),
                match("Pandas", "Rana", "Rami", "Foxes", "Sam", "Lina",
                        TeamId.A, GameDifficulty.EASY, 2, 2, 10, 3));
        var result = TeamBattleStatistics.calculate(matches, null);
        assertEquals("Lions", result.standings().get(0).teamName());
        assertEquals("Pandas", result.standings().get(1).teamName());
        assertEquals("Giraffes", result.standings().get(2).teamName());
    }

    @Test void exactTiesShareRankAndOrderingIsDeterministic() {
        var matches = List.of(
                match("Lions", "Yara", "Nay", "Giraffes", "Dania", "Marwa",
                        TeamId.A, GameDifficulty.EASY, 2, 3, 10, 0),
                match("Pandas", "Rana", "Rami", "Foxes", "Sam", "Lina",
                        TeamId.A, GameDifficulty.EASY, 2, 3, 10, 1));
        var standings = TeamBattleStatistics.calculate(matches, null).standings();
        assertEquals(List.of(1, 1, 3, 3), standings.stream().map(s -> s.rank()).toList());
        assertEquals(List.of("Lions", "Pandas", "Foxes", "Giraffes"),
                standings.stream().map(s -> s.teamName()).toList());
        assertEquals(standings, TeamBattleStatistics.calculate(
                List.of(matches.get(1), matches.get(0)), null).standings());
    }

    @Test void everyMatchContributesTwoAppearancesAndExactlyOneWin() {
        var result = TeamBattleStatistics.calculate(List.of(
                match(TeamId.A, GameDifficulty.EASY, 10, 0),
                match(TeamId.B, GameDifficulty.MEDIUM, 10, 1)), null);
        assertEquals(4, result.standings().stream().mapToInt(s -> s.matches()).sum());
        assertEquals(2, result.standings().stream().mapToInt(s -> s.wins()).sum());
        assertEquals(2, result.standings().stream().mapToInt(s -> s.losses()).sum());
        assertEquals(1, result.matchesAt(GameDifficulty.EASY));
        assertEquals(1, result.matchesAt(GameDifficulty.MEDIUM));
        assertEquals(0, result.matchesAt(GameDifficulty.HARD));
    }

    @Test void calculationDoesNotMutateRecordsAndResultsAreImmutable() {
        var original = match(TeamId.A, GameDifficulty.EASY, 10, 0);
        var newer = match(TeamId.B, GameDifficulty.HARD, 15, 1);
        var input = new ArrayList<>(List.of(original, newer));
        var result = TeamBattleStatistics.calculate(input, null);
        assertEquals(List.of(original, newer), input);
        input.clear();
        assertEquals(2, result.matches());
        assertThrows(UnsupportedOperationException.class, () -> result.standings().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.difficultyCounts().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.standings().get(0).members().clear());
    }
}
