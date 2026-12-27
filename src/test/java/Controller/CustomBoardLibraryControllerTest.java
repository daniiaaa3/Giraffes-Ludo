package Controller;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.CustomBoardDefinition;
import Model.CustomBoardEditor;
import Model.CustomBoardRepository;
import Model.GameDifficulty;

class CustomBoardLibraryControllerTest {

    @TempDir
    Path directory;

    private CustomBoardRepository repository;

    private CustomBoardLibraryController controller;

    @BeforeEach
    void setup() {

        repository =
                new CustomBoardRepository(directory);

        controller =
                new CustomBoardLibraryController(repository);
    }

    private CustomBoardDefinition createBoard(

            String name,

            GameDifficulty difficulty,

            long seconds) throws IOException {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(seconds));

        Instant time = Instant.parse(
                "2026-01-01T00:00:00Z")
                .plusSeconds(seconds);

        CustomBoardDefinition board =
                CustomBoardDefinition.create(

                        name,

                        editor,

                        time);

        repository.save(board);

        return board;
    }

    @Test
    void emptyLibraryContainsNoBoards()
            throws IOException {

        controller.reload();

        assertTrue(
                controller.getAllBoards().isEmpty());

        assertTrue(
                controller.getVisibleBoards().isEmpty());

        assertTrue(
                controller.getUnreadableFiles().isEmpty());

        assertEquals(
                0, controller.getTotalCount());

        assertEquals(
                0, controller.getVisibleCount());
    }

    @Test
    void loadsBoardsInMostRecentlyUpdatedOrder()
            throws IOException {

        CustomBoardDefinition first =
                createBoard(
                        "First",
                        GameDifficulty.EASY,
                        1);

        CustomBoardDefinition second =
                createBoard(
                        "Second",
                        GameDifficulty.MEDIUM,
                        2);

        CustomBoardDefinition third =
                createBoard(
                        "Third",
                        GameDifficulty.HARD,
                        3);

        controller.reload();

        assertEquals(

                List.of(third, second, first),

                controller.getVisibleBoards());

        assertEquals(
                3, controller.getTotalCount());
    }

    @Test
    void searchIgnoresCaseAndOuterWhitespace()
            throws IOException {

        CustomBoardDefinition safari =
                createBoard(
                        "Safari Adventure",
                        GameDifficulty.EASY,
                        1);

        createBoard(
                "Ocean Challenge",
                GameDifficulty.HARD,
                2);

        controller.reload();

        controller.setSearchText("  SAFARI  ");

        assertEquals(

                List.of(safari),

                controller.getVisibleBoards());

        assertEquals(
                1, controller.getVisibleCount());

        assertEquals(
                2, controller.getTotalCount());
    }

    @Test
    void difficultyAndNameFiltersWorkTogether()
            throws IOException {

        createBoard(
                "Safari Easy",
                GameDifficulty.EASY,
                1);

        CustomBoardDefinition hardSafari =
                createBoard(
                        "Safari Hard",
                        GameDifficulty.HARD,
                        2);

        createBoard(
                "Ocean Hard",
                GameDifficulty.HARD,
                3);

        controller.reload();

        controller.setSearchText("Safari");

        controller.setDifficultyFilter(
                GameDifficulty.HARD);

        assertEquals(

                List.of(hardSafari),

                controller.getVisibleBoards());
    }

    @Test
    void resetFiltersRestoresAllBoards()
            throws IOException {

        createBoard(
                "Board A",
                GameDifficulty.EASY,
                1);

        createBoard(
                "Board B",
                GameDifficulty.HARD,
                2);

        controller.reload();

        controller.setSearchText("missing");

        controller.setDifficultyFilter(
                GameDifficulty.MEDIUM);

        assertEquals(
                0, controller.getVisibleCount());

        controller.resetFilters();

        assertEquals(
                2, controller.getVisibleCount());

        assertEquals(
                "", controller.getSearchText());

        assertNull(
                controller.getDifficultyFilter());
    }

    @Test
    void boardsWithIdenticalNamesAreBothDisplayed()
            throws IOException {

        CustomBoardDefinition first =
                createBoard(
                        "My Board",
                        GameDifficulty.EASY,
                        1);

        CustomBoardDefinition second =
                createBoard(
                        "My Board",
                        GameDifficulty.EASY,
                        2);

        controller.reload();

        controller.setSearchText("My Board");

        assertEquals(
                2, controller.getVisibleCount());

        assertNotEquals(
                first.id(), second.id());

        assertEquals(

                List.of(second, first),

                controller.getVisibleBoards());
    }

    @Test
    void damagedFilesDoNotHideValidBoards()
            throws IOException {

        CustomBoardDefinition valid =
                createBoard(
                        "Valid Board",
                        GameDifficulty.MEDIUM,
                        1);

        String damagedFilename =

                UUID.randomUUID()

                        + ".board.properties";

        Files.writeString(

                directory.resolve(damagedFilename),

                "invalid board data");

        controller.reload();

        assertEquals(

                List.of(valid),

                controller.getVisibleBoards());

        assertEquals(

                List.of(damagedFilename),

                controller.getUnreadableFiles());
    }

    @Test
    void reloadReflectsRepositoryChangesAndKeepsFilters()
            throws IOException {

        CustomBoardDefinition original =
                createBoard(
                        "Safari Original",
                        GameDifficulty.HARD,
                        1);

        controller.reload();

        controller.setSearchText("Safari");

        controller.setDifficultyFilter(
                GameDifficulty.HARD);

        repository.delete(original.id());

        CustomBoardDefinition replacement =
                createBoard(
                        "Safari New",
                        GameDifficulty.HARD,
                        2);

        createBoard(
                "Ocean New",
                GameDifficulty.HARD,
                3);

        controller.reload();

        assertEquals(

                List.of(replacement),

                controller.getVisibleBoards());

        assertEquals(
                2, controller.getTotalCount());

        assertEquals(

                GameDifficulty.HARD,

                controller.getDifficultyFilter());
    }

    @Test
    void failedReloadPreservesPreviousCatalog()
            throws IOException {

        CustomBoardDefinition board =
                createBoard(
                        "Existing Board",
                        GameDifficulty.EASY,
                        1);

        controller.reload();

        repository.delete(board.id());

        Files.delete(directory);

        Files.createFile(directory);

        try {

            assertThrows(

                    IOException.class,

                    controller::reload);

            assertEquals(

                    List.of(board),

                    controller.getAllBoards());

        } finally {

            Files.deleteIfExists(directory);

            Files.createDirectories(directory);
        }
    }
    @Test
    void duplicatePreservesLayoutWithNewIdentity()
            throws IOException {

        CustomBoardDefinition original =
                createBoard("Safari", GameDifficulty.HARD, 1);

        controller.reload();

        CustomBoardDefinition copy =
                controller.duplicateBoard(original.id());

        assertNotEquals(original.id(), copy.id());

        assertEquals("Safari (copy)", copy.name());

        assertEquals(original.difficulty(), copy.difficulty());

        assertEquals(original.placement(), copy.placement());

        assertEquals(2, controller.getTotalCount());

        assertEquals(
                original,
                repository.load(original.id()).orElseThrow());

        assertEquals(
                copy,
                repository.load(copy.id()).orElseThrow());
    }

    @Test
    void duplicateSupportsMaximumLengthNames()
            throws IOException {

        String longName = "\uD83E\uDD92".repeat(60);

        CustomBoardDefinition original =
                createBoard(longName, GameDifficulty.EASY, 1);

        controller.reload();

        CustomBoardDefinition copy =
                controller.duplicateBoard(original.id());

        assertTrue(copy.name().endsWith(" (copy)"));

        assertEquals(
                CustomBoardDefinition.MAX_NAME_LENGTH,
                copy.name().codePointCount(
                        0, copy.name().length()));

        assertEquals(original.placement(), copy.placement());
    }

    @Test
    void duplicateRejectsBoardDeletedSinceReload()
            throws IOException {

        CustomBoardDefinition original =
                createBoard("Original", GameDifficulty.EASY, 1);

        controller.reload();

        repository.delete(original.id());

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.duplicateBoard(original.id()));

        assertTrue(repository.list().boards().isEmpty());
    }

    @Test
    void deleteRemovesOnlySelectedBoard()
            throws IOException {

        CustomBoardDefinition first =
                createBoard("Same Name", GameDifficulty.EASY, 1);

        CustomBoardDefinition second =
                createBoard("Same Name", GameDifficulty.EASY, 2);

        controller.reload();

        assertTrue(controller.deleteBoard(first.id()));

        assertTrue(repository.load(first.id()).isEmpty());

        assertEquals(
                second,
                repository.load(second.id()).orElseThrow());

        assertEquals(List.of(second), controller.getAllBoards());

        assertEquals(1, controller.getTotalCount());
    }

    @Test
    void deletingMissingBoardReturnsFalse()
            throws IOException {

        controller.reload();

        assertFalse(controller.deleteBoard(UUID.randomUUID()));

        assertEquals(0, controller.getTotalCount());
    }

    @Test
    void duplicateAndDeletePreserveActiveFilters()
            throws IOException {

        CustomBoardDefinition original =
                createBoard("Safari", GameDifficulty.HARD, 1);

        createBoard("Ocean", GameDifficulty.EASY, 2);

        controller.reload();

        controller.setSearchText("Safari");
        controller.setDifficultyFilter(GameDifficulty.HARD);

        CustomBoardDefinition copy =
                controller.duplicateBoard(original.id());

        assertEquals(2, controller.getVisibleCount());
        assertEquals(3, controller.getTotalCount());

        assertTrue(controller.deleteBoard(original.id()));

        assertEquals(List.of(copy), controller.getVisibleBoards());

        assertEquals("safari", controller.getSearchText());

        assertEquals(
                GameDifficulty.HARD,
                controller.getDifficultyFilter());

        assertEquals(2, controller.getTotalCount());
    }
}