package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TournamentHistoryRepositoryTest {
    @TempDir Path home;
    private static final PlayerEntry A = new PlayerEntry("יארא, Yara=★", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry B = new PlayerEntry("Nay", PlayerColor.BLUE, PlayerAvatar.PANDA);
    private static final PlayerEntry C = new PlayerEntry("Dania", PlayerColor.GREEN);
    private static final Instant BASE = Instant.parse("2026-12-25T00:00:00Z");

    private TournamentHistoryRepository repository() {
        return new TournamentHistoryRepository(home.resolve("tournament-history"));
    }

    private static TournamentSession complete(int rounds, Instant end, boolean tie) {
        List<PlayerEntry> players = tie ? List.of(A,B,C) : List.of(A,B);
        TournamentSession session = new TournamentSession(players, GameDifficulty.MEDIUM, rounds);
        for (int i = 0; i < rounds; i++) {
            List<PlayerEntry> ranking = tie
                    ? switch (i % 3) {
                        case 0 -> List.of(A,B,C);
                        case 1 -> List.of(B,C,A);
                        default -> List.of(C,A,B);
                    }
                    : (i == 1 ? List.of(B,A) : List.of(A,B));
            session.recordRound(session.startRound(), new GameResult(ranking, session.getDifficulty(),
                    Duration.ofSeconds(120 + i), end.minusSeconds(rounds - 1 - i)));
        }
        return session;
    }

    @Test void missingArchiveIsEmptyAndDoesNotCreateDirectories() throws Exception {
        assertTrue(repository().loadAll().records().isEmpty());
        assertEquals(0, repository().loadAll().unreadableCount());
        assertFalse(Files.exists(home.resolve("tournament-history")));
    }

    @Test void reloadPreservesUnicodeAvatarsRoundsAndChampion() throws Exception {
        TournamentSession session = complete(3, BASE, false);
        repository().save(session);
        TournamentHistoryRecord record = repository().loadAll().records().get(0);
        assertEquals(session.getId(), record.id());
        assertEquals(GameDifficulty.MEDIUM, record.difficulty());
        assertEquals(A.name(), record.players().get(0).name());
        assertEquals(PlayerAvatar.FOX, record.players().get(0).avatar());
        assertEquals(PlayerAvatar.PANDA, record.players().get(1).avatar());
        assertEquals(session.getRounds().stream().map(TournamentSession.RoundResult::result).toList(), record.rounds());
        assertEquals(session.getStandings(), record.standings());
        assertEquals(List.of(A), record.champions());
        assertEquals(BASE, record.completedAt());
        assertEquals(Duration.ofSeconds(363), record.totalDuration());
    }

    @Test void fiveRoundsAreRetainedAndRecordsAreNewestFirst() throws Exception {
        TournamentSession newer = complete(5, BASE.plusSeconds(60), false);
        TournamentSession older = complete(3, BASE, false);
        repository().save(newer);
        repository().save(older);
        var records = repository().loadAll().records();
        assertEquals(List.of(newer.getId(), older.getId()), records.stream().map(TournamentHistoryRecord::id).toList());
        assertEquals(5, records.get(0).rounds().size());
        assertEquals(23, records.get(0).standings().get(0).points());
    }

    @Test void retryingTheSaveDoesNotDuplicateTournament() throws Exception {
        TournamentSession session = complete(3, BASE, false);
        repository().save(session);
        repository().save(session);
        assertEquals(1, repository().loadAll().records().size());
    }

    @Test void incompleteAndAbandonedTournamentsAreNeverSaved() throws Exception {
        TournamentSession session = new TournamentSession(List.of(A,B), GameDifficulty.EASY, 3);
        assertThrows(IllegalArgumentException.class, () -> repository().save(session));
        session.startRound();
        session.abandon();
        assertThrows(IllegalArgumentException.class, () -> repository().save(session));
        assertTrue(repository().loadAll().records().isEmpty());
    }

    @Test void corruptArchiveIsReportedWithoutRemovingHealthyData() throws Exception {
        TournamentSession healthy = complete(3, BASE, false);
        repository().save(healthy);
        Path bad = home.resolve("tournament-history/bad.properties");
        Files.writeString(bad, "version=99");
        var loaded = repository().loadAll();
        assertEquals(1, loaded.unreadableCount());
        assertEquals(1, loaded.records().size());
        assertEquals(healthy.getId(), loaded.records().get(0).id());
        assertTrue(Files.exists(bad));
    }

    @Test void sharedChampionshipAndUnrelatedFilesArePreserved() throws Exception {
        Path standard = home.resolve("game-history.csv");
        Path save = home.resolve("saved-game.properties");
        Files.writeString(standard, "existing-history");
        Files.writeString(save, "existing-save");
        TournamentSession session = complete(3, BASE, true);
        repository().save(session);
        assertEquals(List.of(A,B,C), repository().loadAll().records().get(0).champions());
        assertEquals("existing-history", Files.readString(standard));
        assertEquals("existing-save", Files.readString(save));
    }
}

