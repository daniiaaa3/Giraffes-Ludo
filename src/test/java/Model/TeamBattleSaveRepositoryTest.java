package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import Model.TeamBattleSaveRepository.Status;
import org.junit.jupiter.api.io.TempDir;

class TeamBattleSaveRepositoryTest {
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules RULES = new TeamBattleRules(
            "Golden Giraffes", List.of(A1, A2), "Royal Lions", List.of(B1, B2));

    private GameState game(GameDifficulty difficulty) {
        return GameState.forTeamBattle(RULES, new Random(7) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
    }

    @TempDir Path root;

    private TeamBattleSaveRepository repository() {
        return new TeamBattleSaveRepository(root.resolve("saved-team-battles"));
    }

    private TeamBattleSave sample(Instant time) {
        return TeamBattleSave.capture(UUID.randomUUID(), game(GameDifficulty.EASY), time);
    }

    private Path file(TeamBattleSaveRepository repo, UUID id) {
        return repo.getFolder().resolve(id + ".team.properties");
    }

    @Test void missingFolderAndSlotAreNotErrors() throws Exception {
        TeamBattleSaveRepository repo = repository();
        assertEquals(Status.NONE, repo.load(UUID.randomUUID()).status());
        assertTrue(repo.loadAll().isEmpty());
        assertFalse(Files.exists(repo.getFolder()));
    }

    @Test void savesAndReopensUsingANewRepositoryInstance() throws Exception {
        TeamBattleSave original = sample(TIME);
        repository().save(original);
        var loaded = repository().load(original.id());
        assertEquals(Status.VALID, loaded.status());
        assertEquals(original, loaded.save());
        assertEquals(A2, loaded.save().restoreGame().getTeamBattleRules().orElseThrow().partnerOf(A1));
    }

    @Test void updatesSlotWithoutLeavingTemporaryFile() throws Exception {
        TeamBattleSaveRepository repo = repository();
        GameState game = game(GameDifficulty.EASY);
        UUID id = UUID.randomUUID();
        repo.save(TeamBattleSave.capture(id, game, TIME));
        game.forfeitTurn(A1);
        TeamBattleSave updated = TeamBattleSave.capture(id, game, TIME.plusSeconds(30));
        repo.save(updated);
        assertEquals(updated, repo.load(id).save());
        assertEquals(B1, repo.load(id).save().restoreGame().getActivePlayer());
        try (var stream = Files.list(repo.getFolder())) {
            assertEquals(1L, stream.count());
        }
    }

    @Test void newestValidSavesFirstAndCorruptSlotsRemainVisible() throws Exception {
        TeamBattleSaveRepository repo = repository();
        TeamBattleSave older = sample(TIME);
        TeamBattleSave newer = sample(TIME.plusSeconds(120));
        repo.save(older);
        repo.save(newer);
        UUID corrupt = UUID.randomUUID();
        Files.writeString(file(repo, corrupt), "broken");
        Files.writeString(repo.getFolder().resolve(UUID.randomUUID() + ".properties"), "other mode");
        Files.writeString(repo.getFolder().resolve("temporary.tmp"), "ignore");
        var entries = repo.loadAll();
        assertEquals(List.of(newer.id(), older.id(), corrupt),
                entries.stream().map(TeamBattleSaveRepository.LoadResult::id).toList());
        assertEquals(Status.CORRUPT, entries.get(2).status());
    }

    @Test void deletesOnlySelectedMatchAndLeavesOtherModesAlone() throws Exception {
        TeamBattleSaveRepository repo = repository();
        TeamBattleSave first = sample(TIME);
        TeamBattleSave second = sample(TIME);
        repo.save(first);
        repo.save(second);
        Path unrelated = repo.getFolder().resolve(first.id() + ".properties");
        Files.writeString(unrelated, "other mode");
        repo.delete(first.id());
        assertEquals(Status.NONE, repo.load(first.id()).status());
        assertEquals(Status.VALID, repo.load(second.id()).status());
        assertEquals("other mode", Files.readString(unrelated));
        repo.delete(first.id());
    }

    @Test void doesNotOverwriteCorruptedSave() throws Exception {
        TeamBattleSaveRepository repo = repository();
        TeamBattleSave first = sample(TIME);
        repo.save(first);
        Path path = file(repo, first.id());
        Files.writeString(path, "corrupted");
        assertEquals(Status.CORRUPT, repo.load(first.id()).status());
        assertThrows(IOException.class, () -> repo.save(first));
        assertEquals("corrupted", Files.readString(path));
    }

    @Test void incompatibleVersionRemainsVisibleAndIsNotOverwritten() throws Exception {
        TeamBattleSaveRepository repo = repository();
        TeamBattleSave first = sample(TIME);
        repo.save(first);
        Path path = file(repo, first.id());
        String changed = Files.readString(path).replace("format.version=1", "format.version=999");
        Files.writeString(path, changed);
        assertEquals(Status.INCOMPATIBLE, repo.load(first.id()).status());
        assertThrows(IOException.class, () -> repo.save(first));
        assertEquals(changed, Files.readString(path));
    }

    @Test void rejectsFilenameIdMismatch() throws Exception {
        TeamBattleSaveRepository repo = repository();
        TeamBattleSave original = sample(TIME);
        repo.save(original);
        UUID other = UUID.randomUUID();
        Files.copy(file(repo, original.id()), file(repo, other));
        assertEquals(Status.CORRUPT, repo.load(other).status());
        assertEquals(Status.VALID, repo.load(original.id()).status());
    }

    @Test void oversizedFileAndDirectoryAreNotValidSaves() throws Exception {
        TeamBattleSaveRepository repo = repository();
        Files.createDirectories(repo.getFolder());
        UUID large = UUID.randomUUID();
        Files.write(file(repo, large), new byte[2_000_001]);
        assertEquals(Status.CORRUPT, repo.load(large).status());
        UUID directory = UUID.randomUUID();
        Files.createDirectory(file(repo, directory));
        assertEquals(Status.CORRUPT, repo.load(directory).status());
        assertThrows(IOException.class, () -> repo.delete(directory));
        assertTrue(Files.isDirectory(file(repo, directory)));
    }
}
