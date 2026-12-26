package Model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import Model.SpecialSquarePlacementStrategy.Placement;

/**
 * Immutable representation of a named custom board.
 *
 * MVC Component: Model
 * Feature: Custom Board Studio
 */
public record CustomBoardDefinition(
        UUID id,
        String name,
        GameDifficulty difficulty,
        Placement placement,
        Instant createdAt,
        Instant updatedAt) {

    public static final int MAX_NAME_LENGTH = 60;

    public CustomBoardDefinition {

        Objects.requireNonNull(id, "Board ID is required");

        name = validateName(name);

        Objects.requireNonNull(
                difficulty, "Difficulty is required");

        Objects.requireNonNull(
                placement, "Placement is required");

        Objects.requireNonNull(
                createdAt, "Creation time is required");

        Objects.requireNonNull(
                updatedAt, "Update time is required");

        if (updatedAt.isBefore(createdAt)) {

            throw new IllegalArgumentException(
                    "Update time cannot precede creation time.");
        }

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        List<String> errors = rules.validate(placement);

        if (!errors.isEmpty()) {

            throw new IllegalArgumentException(
                    String.join(" ", errors));
        }
    }

    private static String validateName(String name) {

        if (name == null || name.isBlank()) {

            throw new IllegalArgumentException(
                    "Board name is required.");
        }

        String clean = name.strip();

        if (clean.codePointCount(0, clean.length())
                > MAX_NAME_LENGTH) {

            throw new IllegalArgumentException(
                    "Board name is too long.");
        }

        if (clean.codePoints()
                .anyMatch(Character::isISOControl)) {

            throw new IllegalArgumentException(
                    "Board name contains invalid characters.");
        }

        return clean;
    }

    /**
     * Creates a new independently identified board.
     */
    public static CustomBoardDefinition create(
            String name,
            CustomBoardEditor editor,
            Instant now) {

        Objects.requireNonNull(editor);

        return new CustomBoardDefinition(
                UUID.randomUUID(),
                name,
                editor.getDifficulty(),
                editor.getPlacement(),
                now,
                now);
    }

    public static CustomBoardDefinition create(
            String name,
            CustomBoardEditor editor) {

        return create(name, editor, Instant.now());
    }

    /**
     * Updates an existing board without changing its ID
     * or original creation time.
     */
    public CustomBoardDefinition update(
            String name,
            CustomBoardEditor editor,
            Instant now) {

        Objects.requireNonNull(editor);
        Objects.requireNonNull(now);

        if (now.isBefore(updatedAt)) {

            throw new IllegalArgumentException(
                    "Update time cannot move backward.");
        }

        return new CustomBoardDefinition(
                id,
                name,
                editor.getDifficulty(),
                editor.getPlacement(),
                createdAt,
                now);
    }

    public CustomBoardDefinition update(
            String name,
            CustomBoardEditor editor) {

        return update(name, editor, Instant.now());
    }

    /**
     * Opens an independent editable copy of this board.
     */
    public CustomBoardEditor openEditor() {

        return new CustomBoardEditor(
                difficulty,
                placement);
    }

    /**
     * Creates the playable topology of the saved layout.
     */
    public GameBoardTopology createTopology() {

        return CustomBoardRules
                .forDifficulty(difficulty)
                .createTopology(placement);
    }
}