package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import Model.PlayerProfileService.PlayerProfile;

/** Personal profile model tests and edge cases. Developer: Yara Jaber. */
public class PlayerProfileServiceTest {
    private static GameHistoryRecord game(long id, int day, GameDifficulty level, String... names) {
        return new GameHistoryRecord(id, level, LocalDateTime.of(2026,12,day,10,0),
                List.of(names), Duration.ofMinutes(10));
    }
    private static PlayerProfile find(List<PlayerProfile> profiles, String name) {
        return profiles.stream().filter(p -> p.stats().name().equalsIgnoreCase(name)).findFirst().orElseThrow();
    }
    @Test void pp01EmptyHistory() {
        assertTrue(PlayerProfileService.calculate(List.of()).isEmpty());
    }
    @Test void pp02RankAndSummaryMatchLeaderboard() {
        var history = List.of(game(1,1,GameDifficulty.EASY,"Yara","Nay"),
                game(2,2,GameDifficulty.HARD,"Yara","Dania","Nay"));
        var profiles = PlayerProfileService.calculate(history);
        assertEquals(PlayerStatisticsService.calculate(history), profiles.stream().map(PlayerProfile::stats).toList());
        assertEquals(List.of(1,2,3), profiles.stream().map(PlayerProfile::rank).toList());
    }
    @Test void pp03OnlySelectedPlayersMatchesAndActualPosition() {
        var profiles = PlayerProfileService.calculate(List.of(
                game(1,1,GameDifficulty.EASY,"Yara","Nay"),
                game(2,2,GameDifficulty.MEDIUM,"Dania","Nay","Yara"),
                game(3,3,GameDifficulty.HARD,"Nay","Dania")));
        var matches = find(profiles,"Yara").recentMatches();
        assertEquals(2,matches.size());
        assertEquals(2L,matches.get(0).gameId());
        assertEquals(3,matches.get(0).position());
        assertEquals(3,matches.get(0).playerCount());
        assertEquals(GameDifficulty.MEDIUM,matches.get(0).difficulty());
        assertEquals(Duration.ofMinutes(10),matches.get(0).duration());
    }
    @Test void pp04RecentLimitAndTimestampOrdering() {
        var history = new ArrayList<GameHistoryRecord>();
        for (int i=1;i<=8;i++) history.add(game(i, i, GameDifficulty.EASY,"Yara","Nay"));
        history.add(game(99,1,GameDifficulty.HARD,"Yara","Nay"));
        var profile = find(PlayerProfileService.calculate(history),"Yara");
        assertEquals(9,profile.stats().gamesPlayed());
        assertEquals(List.of(8L,7L,6L,5L,4L),profile.recentMatches().stream().map(PlayerProfileService.PersonalMatch::gameId).toList());
    }
    @Test void pp05EqualTimestampUsesDescendingGameId() {
        var p = find(PlayerProfileService.calculate(List.of(game(1,1,GameDifficulty.EASY,"Yara","Nay"),game(2,1,GameDifficulty.EASY,"Yara","Nay"))),"Yara");
        assertEquals(2L,p.recentMatches().get(0).gameId());
    }
    @Test void pp06DuplicateAndCaseVariantsCountOnlyOnce() {
        var p = find(PlayerProfileService.calculate(List.of(game(1,1,GameDifficulty.EASY," Yara ","YARA","Nay"),game(2,2,GameDifficulty.HARD,"Nay","yara"))),"Yara");
        assertEquals(2,p.stats().gamesPlayed());
        assertEquals(2,p.recentMatches().size());
        assertEquals(1,p.recentMatches().get(1).position());
    }
    @Test void pp07MultilingualAndNoVictories() {
        var p = find(PlayerProfileService.calculate(List.of(game(1,1,GameDifficulty.HARD,"يارا","נאי"))),"נאי");
        assertEquals(0,p.stats().wins());
        assertEquals(0.0,p.stats().winRate());
        assertEquals(0,p.stats().gamesAt(GameDifficulty.EASY));
        assertEquals(2,p.recentMatches().get(0).position());
    }
    @Test void pp08ReturnedProfilesAndMatchesAreImmutable() {
        var p = PlayerProfileService.calculate(List.of(game(1,1,GameDifficulty.EASY,"Yara","Nay")));
        assertThrows(UnsupportedOperationException.class, () -> p.clear());
        assertThrows(UnsupportedOperationException.class, () -> p.get(0).recentMatches().clear());
    }
}
