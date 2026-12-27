package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TournamentSaveRepository.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TournamentSaveRepositoryTest {
    @TempDir Path root;
    private static final List<PlayerEntry> PLAYERS = List.of(
            new PlayerEntry("Yara", PlayerColor.RED),
            new PlayerEntry("Nay", PlayerColor.BLUE));
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");

    private TournamentSaveRepository repository() {
        return new TournamentSaveRepository(root.resolve("saved-tournaments"));
    }

    private TournamentSession tournament() {
        return new TournamentSession(PLAYERS, GameDifficulty.EASY, 3);
    }

    private void finish(TournamentSession s) {
        s.recordRound(s.startRound(), new GameResult(PLAYERS, s.getDifficulty(),
                Duration.ofMinutes(4), TIME.minusSeconds(60)));
    }

    private TournamentSave between(TournamentSession s, Instant time) {
        return TournamentSave.captureBetweenRounds(s, TurnTimerOption.OFF, time);
    }

    private TournamentSave sample(Instant time) {
        TournamentSession s = tournament();
        finish(s);
        return between(s, time);
    }

    private Path file(TournamentSaveRepository repo, UUID id) {
        return repo.getFolder().resolve(id + ".properties");
    }

    @Test void missingDirectoryAndSlotAreNotErrors() throws Exception {
        TournamentSaveRepository repo = repository();
        assertEquals(Status.NONE, repo.load(UUID.randomUUID()).status());
        assertTrue(repo.loadAll().isEmpty());
        assertFalse(Files.exists(repo.getFolder()));
    }

    @Test void storesAndReopensTournamentFromAnotherRepository() throws Exception {
        TournamentSave first = sample(TIME);
        repository().save(first);
        var result = repository().load(first.checkpoint().id());
        assertEquals(Status.VALID, result.status());
        assertEquals(first, result.save());
        assertEquals(first.restoreTournament().getStandings(),
                result.save().restoreTournament().getStandings());
    }

    @Test void updatesSameSlotWithNewRoundProgress() throws Exception {
        TournamentSaveRepository repo = repository();
        TournamentSession s = tournament();
        finish(s);
        repo.save(between(s, TIME));
        finish(s);
        TournamentSave later = between(s, TIME.plusSeconds(90));
        repo.save(later);
        assertEquals(later, repo.load(s.getId()).save());
        assertEquals(1, repo.loadAll().size());
        assertEquals(3, repo.loadAll().get(0).save().nextRoundNumber());
        try (var files = Files.list(repo.getFolder())) {
            assertEquals(1, files.count(), "No temporary files should remain.");
        }
    }

    @Test void storesAnActiveRoundWithBoardAndTimer() throws Exception {
        TournamentSession s = tournament();
        finish(s);
        s.startRound();
        GameState game = GameState.forDifficulty(PLAYERS, new Random(9), GameDifficulty.EASY);
        game.setTurnTimer(TurnTimerOption.SECONDS_60, 31000);
        TournamentSave save = TournamentSave.captureActive(
                s, TurnTimerOption.SECONDS_60, game, TIME);
        repository().save(save);
        TournamentSave restored = repository().load(s.getId()).save();
        assertEquals(save, restored);
        assertEquals(31000, restored.restoreActiveRound().orElseThrow().getTurnTimerRemainingMillis());
    }

    @Test void multipleSlotsAreSortedNewestFirstAndDeletedIndependently() throws Exception {
        TournamentSaveRepository repo = repository();
        TournamentSave old = sample(TIME);
        TournamentSave recent = sample(TIME.plusSeconds(120));
        repo.save(old);
        repo.save(recent);
        assertEquals(List.of(recent.checkpoint().id(), old.checkpoint().id()),
                repo.loadAll().stream().map(TournamentSaveRepository.LoadResult::id).toList());
        repo.delete(recent.checkpoint().id());
        assertEquals(Status.NONE, repo.load(recent.checkpoint().id()).status());
        assertEquals(old, repo.load(old.checkpoint().id()).save());
        repo.delete(recent.checkpoint().id());
    }

    @Test void damagedSlotDoesNotHideValidSavesOrGetSilentlyOverwritten() throws Exception {
        TournamentSaveRepository repo = repository();
        TournamentSave healthy = sample(TIME);
        TournamentSave damaged = sample(TIME);
        repo.save(healthy);
        repo.save(damaged);
        Path damagedFile = file(repo, damaged.checkpoint().id());
        Files.writeString(damagedFile, "broken");
        var entries = repo.loadAll();
        assertEquals(2, entries.size());
        assertEquals(Status.VALID, entries.get(0).status());
        assertEquals(Status.CORRUPT, entries.get(1).status());
        assertNull(entries.get(1).save());
        assertThrows(IOException.class, () -> repo.save(damaged));
        assertEquals("broken", Files.readString(damagedFile));
        repo.delete(damaged.checkpoint().id());
        repo.save(damaged);
        assertEquals(Status.VALID, repo.load(damaged.checkpoint().id()).status());
    }

    @Test void incompatibleFormatHasItsOwnStatus() throws Exception {
        TournamentSaveRepository repo = repository();
        TournamentSave save = sample(TIME);
        repo.save(save);
        Path path = file(repo, save.checkpoint().id());
        Files.writeString(path, Files.readString(path).replace("format.version=1", "format.version=999"));
        var loaded = repo.load(save.checkpoint().id());
        assertEquals(Status.INCOMPATIBLE, loaded.status());
        assertNull(loaded.save());
    }

    @Test void rejectsRenamedSaveWithWrongTournamentIdentity() throws Exception {
        TournamentSaveRepository repo = repository();
        TournamentSave save = sample(TIME);
        repo.save(save);
        UUID wrong = UUID.randomUUID();
        Files.copy(file(repo, save.checkpoint().id()), file(repo, wrong));
        assertEquals(Status.CORRUPT, repo.load(wrong).status());
        assertEquals(Status.VALID, repo.load(save.checkpoint().id()).status());
    }

    @Test void regularSaveAndCompletedHistoryAreNeverModified() throws Exception {
        Path regular = root.resolve("saved-game.properties");
        Path history = Files.createDirectories(root.resolve("tournament-history"))
                .resolve(UUID.randomUUID() + ".properties");
        Files.writeString(regular, "existing regular game");
        Files.writeString(history, "existing championship history");
        TournamentSaveRepository repo = repository();
        TournamentSave save = sample(TIME);
        repo.save(save);
        assertEquals(1, repo.loadAll().size());
        repo.delete(save.checkpoint().id());
        assertEquals("existing regular game", Files.readString(regular));
        assertEquals("existing championship history", Files.readString(history));
    }

    @Test void ignoresUnrelatedFilesAndFailsGracefullyWhenStorageIsBlocked() throws Exception {
        TournamentSaveRepository repo = repository();
        Files.createDirectories(repo.getFolder());
        Files.writeString(repo.getFolder().resolve("notes.properties"), "unrelated");
        Files.writeString(repo.getFolder().resolve("tournament-save-leftover.tmp"), "temporary");
        assertTrue(repo.loadAll().isEmpty());
        Path blocked = root.resolve("blocked");
        Files.writeString(blocked, "file, not directory");
        TournamentSaveRepository blockedRepo = new TournamentSaveRepository(blocked);
        assertThrows(IOException.class, () -> blockedRepo.save(sample(TIME)));
        assertEquals("file, not directory", Files.readString(blocked));
    }
}
