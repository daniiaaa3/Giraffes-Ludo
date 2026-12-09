package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Unit tests for game history CSV persistence.
 *
 * SRS: FR-9.1, FR-9.2, FR-9.3, FR-9.5, FR-9.6
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
class GameHistoryRepositoryTest {

    private static final String HEADER =
            "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),"
            + "1st_place_name,2nd_place_name,3rd_place_name,"
            + "4rd_place_name,game_duration(HH:MM:SS)";

    @TempDir
    Path tempDir;

    private Path file;
    private GameHistoryRepository repository;

    @BeforeEach
    void setUp() {
        file = tempDir.resolve("game-history.csv");
        repository = new GameHistoryRepository(
                file, ZoneId.of("UTC"));
    }

    private GameResult result(String... names) {

        List<PlayerEntry> players = new ArrayList<>();

        for (int i = 0; i < names.length; i++) {
            players.add(new PlayerEntry(
                    names[i], PlayerColor.values()[i]));
        }

        return new GameResult(
                players,
                GameDifficulty.HARD,
                Duration.ofSeconds(1514),
                Instant.parse("2026-12-09T10:30:00Z"));
    }

    // GH-01
    @Test
    void missingFileReturnsEmptyHistory() throws IOException {

        assertFalse(Files.exists(file));
        assertTrue(repository.loadAll().isEmpty());
    }

    // GH-02
    @Test
    void firstSaveCreatesCsvFile() throws IOException {

        repository.save(result("Yara", "Nay"));

        assertTrue(Files.exists(file));
        assertEquals(1, repository.loadAll().size());
    }

    // GH-03
    @Test
    void csvPreservesOfficialHeader() throws IOException {

        repository.save(result("Yara", "Nay"));

        assertEquals(HEADER,
                Files.readAllLines(file).get(0));
    }

    // GH-04
    @Test
    void savesTwoPlayerGame() throws IOException {

        repository.save(result("Yara", "Nay"));

        GameHistoryRecord record =
                repository.loadAll().get(0);

        assertEquals("Yara", record.playerNameAt(1));
        assertEquals("Nay", record.playerNameAt(2));
        assertEquals("", record.playerNameAt(3));
        assertEquals("", record.playerNameAt(4));

        assertEquals(
                "1,hard,09/12/2026;10:30:00,Yara,Nay,,,00:25:14",
                Files.readAllLines(file).get(1));
    }

    // GH-05
    @Test
    void savesThreePlayerGame() throws IOException {

        repository.save(
                result("Yara", "Nay", "Marwa"));

        GameHistoryRecord record =
                repository.loadAll().get(0);

        assertEquals(3, record.ranking().size());
        assertEquals("Marwa", record.playerNameAt(3));
        assertEquals("", record.playerNameAt(4));
    }

    // GH-06
    @Test
    void savesFourPlayerGame() throws IOException {

        repository.save(
                result("Yara", "Nay", "Marwa", "Dania"));

        GameHistoryRecord record =
                repository.loadAll().get(0);

        assertEquals(
                List.of("Yara", "Nay", "Marwa", "Dania"),
                record.ranking());
    }

    // GH-07
    @Test
    void assignsUniqueSequentialIds() throws IOException {

        GameHistoryRecord first =
                repository.save(result("Yara", "Nay"));

        GameHistoryRecord second =
                repository.save(result("Marwa", "Dania"));

        assertEquals(1L, first.gameId());
        assertEquals(2L, second.gameId());
        assertNotEquals(first.gameId(), second.gameId());
    }

    // GH-08
    @Test
    void appendsWithoutOverwritingOldGames() throws IOException {

        repository.save(result("Yara", "Nay"));

        String originalContent = Files.readString(file);

        repository.save(result("Marwa", "Dania"));

        assertTrue(
                Files.readString(file).startsWith(originalContent));

        List<GameHistoryRecord> records =
                repository.loadAll();

        assertEquals(2, records.size());
        assertEquals("Yara", records.get(0).playerNameAt(1));
        assertEquals("Marwa", records.get(1).playerNameAt(1));
    }

    // GH-09
    @Test
    void historyPersistsAcrossRepositoryInstances()
            throws IOException {

        GameHistoryRecord saved =
                repository.save(result("Yara", "Nay"));

        GameHistoryRepository reopened =
                new GameHistoryRepository(
                        file, ZoneId.of("UTC"));

        assertEquals(List.of(saved), reopened.loadAll());

        GameHistoryRecord next =
                reopened.save(result("Marwa", "Dania"));

        assertEquals(2L, next.gameId());
        assertEquals(2, reopened.loadAll().size());
    }

    // GH-10
    @Test
    void preservesDifficultyTimestampAndDuration()
            throws IOException {

        repository.save(result("Yara", "Nay"));

        GameHistoryRecord record =
                repository.loadAll().get(0);

        assertEquals(GameDifficulty.HARD,
                record.difficulty());

        assertEquals(
                LocalDateTime.of(2026, 12, 9, 10, 30),
                record.completedAt());

        assertEquals(
                Duration.ofSeconds(1514),
                record.duration());
    }

    // GH-11
    @Test
    void supportsCommasAndQuotesInPlayerNames()
            throws IOException {

        repository.save(
                result("Yara, Jaber", "Nay \"Player\""));

        GameHistoryRecord record =
                repository.loadAll().get(0);

        assertEquals("Yara, Jaber",
                record.playerNameAt(1));

        assertEquals("Nay \"Player\"",
                record.playerNameAt(2));
    }

    // GH-12
    @Test
    void invalidHeaderDoesNotOverwriteExistingFile()
            throws IOException {

        String invalidContent = "invalid,header";

        Files.writeString(file, invalidContent);

        assertThrows(IOException.class,
                () -> repository.loadAll());

        assertThrows(IOException.class,
                () -> repository.save(result("Yara", "Nay")));

        assertEquals(invalidContent,
                Files.readString(file));
    }
}