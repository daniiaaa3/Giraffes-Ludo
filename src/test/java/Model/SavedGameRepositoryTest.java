package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.SavedGameRepository.LoadResult;
import Model.SavedGameRepository.Status;

/** Assignment 7, Bonus 1: safe, versioned, atomic save file handling. */
class SavedGameRepositoryTest {

    private static final Instant WHEN = Instant.parse("2027-01-01T12:30:00Z");

    @TempDir
    Path folder;

    private Path saveFile;
    private SavedGameRepository repository;
    private GameSnapshot snapshot;

    @BeforeEach
    void setUp() {
        saveFile = folder.resolve("saved-game.properties");
        repository = new SavedGameRepository(saveFile);
        List<PlayerEntry> players = new ArrayList<>();
        players.add(new PlayerEntry("Ana", PlayerColor.RED));
        players.add(new PlayerEntry("Ben \u00e9\u05d0", PlayerColor.BLUE));
        GameState game = GameState.forDifficulty(
                players, new Random(3), GameDifficulty.HARD);
        Random dice = new Random(8);
        for (int i = 0; i < 25 && !game.isGameOver(); i++) {
            PlayerEntry p = game.getActivePlayer();
            game.recordAdvancedRoll(p, 1 + dice.nextInt(6), 1 + dice.nextInt(6));
            if (game.isAwaitingMove()) {
                game.movePiece(p, game.getSelectablePieces().get(0));
            }
        }
        snapshot = game.createSnapshot();
    }

    @Test
    void missingFileIsReportedAsNone() {
        LoadResult result = repository.load();
        assertEquals(Status.NONE, result.status());
        assertNull(result.snapshot());
        assertFalse(repository.exists());
    }

    @Test
    void savedGameLoadsBackIdentically() throws IOException {
        repository.save(snapshot, WHEN);
        LoadResult result = repository.load();
        assertEquals(Status.VALID, result.status());
        assertEquals(snapshot, result.snapshot());
        assertEquals(WHEN, result.savedAt());
    }

    @Test
    void saveFileIsVersionedAndHasAChecksum() throws IOException {
        repository.save(snapshot, WHEN);
        String text = Files.readString(saveFile, StandardCharsets.UTF_8);
        assertTrue(text.contains("format.version=" + GameSnapshotCodec.FORMAT_VERSION));
        assertTrue(text.contains("checksum="));
    }

    @Test
    void savingTwiceKeepsOnlyTheLatestSave() throws IOException {
        repository.save(snapshot, WHEN);
        repository.save(snapshot, WHEN.plusSeconds(60));
        assertEquals(WHEN.plusSeconds(60), repository.load().savedAt());
    }

    @Test
    void noTemporaryFilesAreLeftBehind() throws IOException {
        repository.save(snapshot, WHEN);
        repository.save(snapshot, WHEN.plusSeconds(1));
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of("saved-game.properties"),
                    files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    void garbageFileIsCorruptAndLeftUntouched() throws IOException {
        Files.writeString(saveFile, "this is not a save\n\u0000\u0001");
        LoadResult result = repository.load();
        assertEquals(Status.CORRUPT, result.status());
        assertEquals("this is not a save\n\u0000\u0001",
                Files.readString(saveFile));
    }

    @Test
    void emptyFileIsCorrupt() throws IOException {
        Files.writeString(saveFile, "");
        assertEquals(Status.CORRUPT, repository.load().status());
    }

    @Test
    void truncatedFileIsCorrupt() throws IOException {
        repository.save(snapshot, WHEN);
        String text = Files.readString(saveFile);
        Files.writeString(saveFile, text.substring(0, text.length() / 2));
        assertEquals(Status.CORRUPT, repository.load().status());
    }

    @Test
    void editedFileFailsTheChecksum() throws IOException {
        repository.save(snapshot, WHEN);
        String text = Files.readString(saveFile);
        assertTrue(text.contains("sixes=0") || text.contains("sixes=1"));
        String edited = text.contains("sixes=0")
                ? text.replace("sixes=0", "sixes=1")
                : text.replace("sixes=1", "sixes=0");
        Files.writeString(saveFile, edited);
        assertEquals(Status.CORRUPT, repository.load().status());
    }

    @Test
    void newerFormatVersionIsIncompatibleNotCorrupt() throws IOException {
        repository.save(snapshot, WHEN);
        String text = Files.readString(saveFile).replace(
                "format.version=" + GameSnapshotCodec.FORMAT_VERSION,
                "format.version=" + (GameSnapshotCodec.FORMAT_VERSION + 1));
        Files.writeString(saveFile, text);
        LoadResult result = repository.load();
        assertEquals(Status.INCOMPATIBLE, result.status());
        assertNotNull(result.message());
        assertTrue(Files.exists(saveFile));
    }

    @Test
    void anUnreadableSaveIsSetAsideBeforeBeingReplaced() throws IOException {
        Files.writeString(saveFile, "broken");
        repository.save(snapshot, WHEN);
        assertEquals(Status.VALID, repository.load().status());
        assertEquals("broken", Files.readString(
                folder.resolve("saved-game.properties.unreadable")));
    }

    @Test
    void completedGameHistoryIsNeverTouched() throws IOException {
        Path history = folder.resolve("game-history.csv");
        String content = "date,winner\n2027-01-01,Ana\n";
        Files.writeString(history, content);

        repository.save(snapshot, WHEN);
        Files.writeString(saveFile, "damaged");
        repository.save(snapshot, WHEN);
        repository.delete();

        assertEquals(content, Files.readString(history));
    }

    @Test
    void deleteRemovesTheSave() throws IOException {
        repository.save(snapshot, WHEN);
        repository.delete();
        assertEquals(Status.NONE, repository.load().status());
        repository.delete(); // deleting twice is harmless
    }

    @Test
    void saveCreatesAMissingFolder() throws IOException {
        SavedGameRepository nested = new SavedGameRepository(
                folder.resolve("a").resolve("b").resolve("save.properties"));
        nested.save(snapshot, WHEN);
        assertEquals(Status.VALID, nested.load().status());
    }
}
