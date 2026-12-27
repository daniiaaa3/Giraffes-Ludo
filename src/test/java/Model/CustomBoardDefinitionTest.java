package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.SpecialSquarePlacementStrategy.Placement;

public class CustomBoardDefinitionTest {

    private static final Instant CREATED =
            Instant.parse("2026-12-26T10:00:00Z");

    private static final Instant UPDATED =
            CREATED.plusSeconds(60);

    private CustomBoardEditor completeEditor(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(42));

        return editor;
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void completeBoardCanBeCreated(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                completeEditor(difficulty);

        CustomBoardDefinition board =
                CustomBoardDefinition.create(
                        "My Board",
                        editor,
                        CREATED);

        assertNotNull(board.id());

        assertEquals("My Board", board.name());

        assertEquals(difficulty, board.difficulty());

        assertEquals(
                editor.getPlacement(),
                board.placement());

        assertEquals(CREATED, board.createdAt());

        assertEquals(CREATED, board.updatedAt());

        assertEquals(
                difficulty,
                board.createTopology().getDifficulty());
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void reopeningCreatesIndependentEditor(
            GameDifficulty difficulty) {

        CustomBoardEditor original =
                completeEditor(difficulty);

        CustomBoardDefinition board =
                CustomBoardDefinition.create(
                        "Original",
                        original,
                        CREATED);

        CustomBoardEditor reopened =
                board.openEditor();

        assertEquals(
                board.placement(),
                reopened.getPlacement());

        assertTrue(reopened.isComplete());

        assertFalse(reopened.canUndo());

        reopened.clear();

        assertFalse(reopened.isComplete());

        assertTrue(original.isComplete());

        assertTrue(board.openEditor().isComplete());

        assertEquals(
                original.getPlacement(),
                board.placement());
    }

    @Test
    void updatingPreservesIdentityAndCreationTime() {

        CustomBoardDefinition original =
                CustomBoardDefinition.create(
                        "Original Board",
                        completeEditor(GameDifficulty.MEDIUM),
                        CREATED);

        CustomBoardEditor editor =
                original.openEditor();

        editor.randomize(new Random(81));

        CustomBoardDefinition updated =
                original.update(
                        "Renamed Board",
                        editor,
                        UPDATED);

        assertEquals(original.id(), updated.id());

        assertEquals(
                original.createdAt(),
                updated.createdAt());

        assertEquals(UPDATED, updated.updatedAt());

        assertEquals("Renamed Board", updated.name());

        assertEquals(
                editor.getPlacement(),
                updated.placement());

        assertEquals("Original Board", original.name());

        assertEquals(CREATED, original.updatedAt());
    }

    @Test
    void differentBoardsHaveDifferentIdentifiers() {

        CustomBoardEditor editor =
                completeEditor(GameDifficulty.EASY);

        CustomBoardDefinition first =
                CustomBoardDefinition.create(
                        "Board", editor, CREATED);

        CustomBoardDefinition second =
                CustomBoardDefinition.create(
                        "Board", editor, CREATED);

        assertNotEquals(first.id(), second.id());
    }

    @Test
    void invalidNamesAreRejected() {

        CustomBoardEditor editor =
                completeEditor(GameDifficulty.EASY);

        assertThrows(
                IllegalArgumentException.class,
                () -> CustomBoardDefinition.create(
                        null, editor, CREATED));

        assertThrows(
                IllegalArgumentException.class,
                () -> CustomBoardDefinition.create(
                        "   ", editor, CREATED));

        assertThrows(
                IllegalArgumentException.class,
                () -> CustomBoardDefinition.create(
                        "A".repeat(61), editor, CREATED));

        assertThrows(
                IllegalArgumentException.class,
                () -> CustomBoardDefinition.create(
                        "Board\nName", editor, CREATED));
    }

    @Test
    void unicodeNamesArePreservedAndTrimmed() {

        CustomBoardDefinition board =
                CustomBoardDefinition.create(
                        "   לוח המשחק שלי   ",
                        completeEditor(GameDifficulty.EASY),
                        CREATED);

        assertEquals(
                "לוח המשחק שלי",
                board.name());
    }

    @Test
    void incompleteBoardsCannotBeCreatedOrUpdated() {

        CustomBoardEditor empty =
                new CustomBoardEditor(GameDifficulty.HARD);

        assertThrows(
                IllegalArgumentException.class,
                () -> CustomBoardDefinition.create(
                        "Incomplete", empty, CREATED));

        CustomBoardDefinition valid =
                CustomBoardDefinition.create(
                        "Valid",
                        completeEditor(GameDifficulty.HARD),
                        CREATED);

        assertThrows(
                IllegalArgumentException.class,
                () -> valid.update(
                        "Incomplete", empty, UPDATED));
    }

    @Test
    void timestampsMustFollowChronologicalOrder() {

        CustomBoardDefinition board =
                CustomBoardDefinition.create(
                        "Board",
                        completeEditor(GameDifficulty.EASY),
                        CREATED);

        assertThrows(
                IllegalArgumentException.class,
                () -> board.update(
                        "Board",
                        board.openEditor(),
                        CREATED.minusSeconds(1)));

        assertThrows(
                IllegalArgumentException.class,
                () -> new CustomBoardDefinition(
                        UUID.randomUUID(),
                        "Board",
                        board.difficulty(),
                        board.placement(),
                        UPDATED,
                        CREATED));
    }

    @Test
    void invalidPlacementCannotBypassValidation() {

        Placement invalid = new Placement(
                Set.of(),
                Map.of(),
                Set.of());

        assertThrows(
                IllegalArgumentException.class,
                () -> new CustomBoardDefinition(
                        UUID.randomUUID(),
                        "Invalid Board",
                        GameDifficulty.MEDIUM,
                        invalid,
                        CREATED,
                        CREATED));
    }
}