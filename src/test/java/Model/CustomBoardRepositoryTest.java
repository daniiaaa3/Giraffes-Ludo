package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

public class CustomBoardRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    private static final Instant CREATED =
            Instant.parse("2026-12-26T10:00:00Z");

    private CustomBoardRepository repository() {

        return new CustomBoardRepository(
                temporaryDirectory.resolve("custom-boards"));
    }

    private CustomBoardDefinition board(
            String name,
            GameDifficulty difficulty,
            Instant time) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(42));

        return CustomBoardDefinition.create(
                name, editor, time);
    }

    private Path fileFor(
            CustomBoardRepository repository,
            CustomBoardDefinition board) {

        return repository.getDirectory()
                .resolve(board.id() + ".board.properties");
    }

    @Test
    void missingDirectoryReturnsEmptyCatalog()
            throws IOException {

        CustomBoardRepository repository = repository();

        assertTrue(repository.list().boards().isEmpty());

        assertTrue(
                repository.list().unreadableFiles().isEmpty());

        assertTrue(
                repository.load(UUID.randomUUID()).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void boardSurvivesRepositoryRestart(
            GameDifficulty difficulty) throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition original =
                board("My Board", difficulty, CREATED);

        repository.save(original);

        CustomBoardRepository reopened =
                new CustomBoardRepository(
                        repository.getDirectory());

        CustomBoardDefinition loaded =
                reopened.load(original.id()).orElseThrow();

        assertEquals(original, loaded);

        assertEquals(
                original.placement(),
                loaded.placement());

        assertTrue(loaded.openEditor().isComplete());

        assertEquals(
                original,
                reopened.list().boards().get(0));
    }

    @Test
    void updatingBoardDoesNotCreateDuplicate()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition original =
                board("Original", GameDifficulty.MEDIUM, CREATED);

        repository.save(original);

        CustomBoardEditor editor =
                original.openEditor();

        editor.randomize(new Random(88));

        CustomBoardDefinition updated =
                original.update(
                        "Updated",
                        editor,
                        CREATED.plusSeconds(60));

        repository.save(updated);

        assertEquals(
                updated,
                repository.load(original.id()).orElseThrow());

        assertEquals(
                1, repository.list().boards().size());

        assertEquals(
                original.id(), updated.id());
    }

    @Test
    void boardsWithSameNameRemainIndependent()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition first =
                board("Same Name", GameDifficulty.EASY, CREATED);

        CustomBoardDefinition second =
                board("Same Name", GameDifficulty.HARD, CREATED);

        repository.save(first);
        repository.save(second);

        assertEquals(
                2, repository.list().boards().size());

        assertEquals(
                first,
                repository.load(first.id()).orElseThrow());

        assertEquals(
                second,
                repository.load(second.id()).orElseThrow());
    }

    @Test
    void deleteRemovesOnlySelectedBoard()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition first =
                board("First", GameDifficulty.EASY, CREATED);

        CustomBoardDefinition second =
                board("Second", GameDifficulty.HARD, CREATED);

        repository.save(first);
        repository.save(second);

        assertTrue(repository.delete(first.id()));

        assertTrue(repository.load(first.id()).isEmpty());

        assertEquals(
                second,
                repository.load(second.id()).orElseThrow());

        assertFalse(repository.delete(first.id()));

        assertEquals(
                1, repository.list().boards().size());
    }

    @Test
    void catalogSortsMostRecentlyUpdatedBoardFirst()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition first =
                board("First", GameDifficulty.EASY, CREATED);

        CustomBoardDefinition second =
                board(
                        "Second",
                        GameDifficulty.HARD,
                        CREATED.plusSeconds(60));

        repository.save(first);
        repository.save(second);

        assertEquals(
                List.of(second, first),
                repository.list().boards());
    }

    @Test
    void corruptedBoardDoesNotBlockValidBoards()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition damaged =
                board("Damaged", GameDifficulty.EASY, CREATED);

        CustomBoardDefinition valid =
                board("Valid", GameDifficulty.HARD, CREATED);

        repository.save(damaged);
        repository.save(valid);

        Path file = fileFor(repository, damaged);

        String text = Files.readString(file);

        Files.writeString(
                file,
                text.replace("name=Damaged", "name=Changed"));

        assertThrows(
                IOException.class,
                () -> repository.load(damaged.id()));

        CustomBoardRepository.Catalog catalog =
                repository.list();

        assertEquals(
                List.of(valid),
                catalog.boards());

        assertEquals(
                List.of(file.getFileName().toString()),
                catalog.unreadableFiles());
    }

    @Test
    void unsupportedFormatIsRejected()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition original =
                board("Original", GameDifficulty.EASY, CREATED);

        repository.save(original);

        Path file = fileFor(repository, original);

        String text = Files.readString(file);

        Files.writeString(
                file,
                text.replace(
                        "format.version=1",
                        "format.version=999"));

        assertThrows(
                IOException.class,
                () -> repository.load(original.id()));

        assertTrue(repository.list().boards().isEmpty());

        assertEquals(
                1,
                repository.list().unreadableFiles().size());
    }

    @Test
    void mismatchedFilenameIsRejected()
            throws IOException {

        CustomBoardRepository repository = repository();

        CustomBoardDefinition original =
                board("Original", GameDifficulty.EASY, CREATED);

        repository.save(original);

        UUID differentId = UUID.randomUUID();

        Path renamed = repository.getDirectory()
                .resolve(differentId + ".board.properties");

        Files.move(
                fileFor(repository, original),
                renamed);

        assertThrows(
                IOException.class,
                () -> repository.load(differentId));

        assertTrue(repository.list().boards().isEmpty());

        assertEquals(
                1,
                repository.list().unreadableFiles().size());
    }

    @Test
    void unicodeNameIsPreservedAndCannotControlFilename()
            throws IOException {

        CustomBoardRepository repository = repository();

        String name = "../לוח המשחק שלי";

        CustomBoardDefinition original =
                board(name, GameDifficulty.MEDIUM, CREATED);

        repository.save(original);

        assertEquals(
                name,
                repository.load(original.id())
                        .orElseThrow().name());

        assertTrue(
                Files.exists(fileFor(repository, original)));

        assertEquals(
                1, repository.list().boards().size());
    }

    @Test
    void unrelatedFilesAreIgnored()
            throws IOException {

        CustomBoardRepository repository = repository();

        Files.createDirectories(repository.getDirectory());

        Files.writeString(
                repository.getDirectory().resolve("notes.txt"),
                "Not a custom board.");

        assertTrue(repository.list().boards().isEmpty());

        assertTrue(
                repository.list().unreadableFiles().isEmpty());
    }

    @Test
    void catalogCannotBeModifiedExternally()
            throws IOException {

        CustomBoardRepository repository = repository();

        repository.save(
                board(
                        "Board",
                        GameDifficulty.EASY,
                        CREATED));

        CustomBoardRepository.Catalog catalog =
                repository.list();

        assertThrows(
                UnsupportedOperationException.class,
                () -> catalog.boards().clear());

        assertThrows(
                UnsupportedOperationException.class,
                () -> catalog.unreadableFiles().add("fake"));

        assertEquals(
                1, repository.list().boards().size());
    }
}