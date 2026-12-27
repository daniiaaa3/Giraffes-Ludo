package Controller;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import Model.CustomBoardDefinition;
import Model.CustomBoardEditor;
import Model.CustomBoardEditor.SquareType;
import Model.CustomBoardRepository;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;

/**
 * Coordinates custom board editing and persistence.
 *
 * MVC Component: Controller
 * Feature: Custom Board Studio
 */
public final class CustomBoardStudioController {

    private final CustomBoardRepository repository;

    private CustomBoardEditor editor;

    private CustomBoardDefinition savedBoard;

    private String name = "";

    private String originalName;

    private GameDifficulty originalDifficulty;

    private Map<BoardCell, SquareType> originalSquares;

    /**
     * Opens a new blank board.
     */
    public CustomBoardStudioController(
            CustomBoardRepository repository,
            GameDifficulty difficulty) {

        this.repository = Objects.requireNonNull(repository);

        editor = new CustomBoardEditor(difficulty);

        rememberBaseline();
    }

    /**
     * Opens an existing saved board for editing.
     */
    public CustomBoardStudioController(
            CustomBoardRepository repository,
            CustomBoardDefinition board) {

        this.repository = Objects.requireNonNull(repository);

        savedBoard = Objects.requireNonNull(board);

        editor = board.openEditor();

        name = board.name();

        rememberBaseline();
    }

    public CustomBoardEditor getEditor() {
        return editor;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {

        this.name = Objects.requireNonNull(name);
    }

    public Optional<CustomBoardDefinition> getSavedBoard() {

        return Optional.ofNullable(savedBoard);
    }

    /**
     * Changes difficulty and starts a fresh layout.
     * The saved version is not changed until save().
     */
    public boolean changeDifficulty(
            GameDifficulty difficulty) {

        Objects.requireNonNull(difficulty);

        if (editor.getDifficulty() == difficulty) {
            return false;
        }

        editor = new CustomBoardEditor(difficulty);

        return true;
    }

    public boolean place(
            BoardCell cell,
            SquareType type) {

        return editor.setSquare(cell, type);
    }

    public boolean undo() {
        return editor.undo();
    }

    public boolean redo() {
        return editor.redo();
    }

    public boolean clear() {
        return editor.clear();
    }

    public boolean randomize(Random random) {

        return editor.randomize(random);
    }

    /**
     * Detects layout, difficulty or name changes.
     */
    public boolean isDirty() {

        return !name.strip().equals(originalName)

                || editor.getDifficulty()
                        != originalDifficulty

                || !editor.getPlacedSquares()
                        .equals(originalSquares);
    }

    public String getNameError() {

        String clean = name.strip();

        if (clean.isBlank()) {

            return "Enter a board name.";
        }

        if (clean.codePointCount(0, clean.length())
                > CustomBoardDefinition.MAX_NAME_LENGTH) {

            return "Board name must contain at most "
                    + CustomBoardDefinition.MAX_NAME_LENGTH
                    + " characters.";
        }

        if (clean.codePoints()
                .anyMatch(Character::isISOControl)) {

            return "Board name contains invalid characters.";
        }

        return "";
    }

    public boolean canSave() {

        return editor.isComplete()
                && getNameError().isEmpty()
                && isDirty();
    }

    /**
     * Persists a valid board.
     *
     * An existing board retains its identity.
     * Failed writes do not mark the draft as saved.
     */
    public CustomBoardDefinition save()
            throws IOException {

        if (!editor.isComplete()) {

            throw new IllegalArgumentException(
                    "Complete the board before saving.");
        }

        if (!getNameError().isEmpty()) {

            throw new IllegalArgumentException(
                    getNameError());
        }

        if (savedBoard != null && !isDirty()) {

            return savedBoard;
        }

        CustomBoardDefinition candidate;

        if (savedBoard == null) {

            candidate = CustomBoardDefinition.create(
                    name, editor);

        } else {

            candidate = savedBoard.update(
                    name, editor);
        }

        repository.save(candidate);

        savedBoard = candidate;

        name = candidate.name();

        rememberBaseline();

        return savedBoard;
    }

    private void rememberBaseline() {

        originalName = name.strip();

        originalDifficulty = editor.getDifficulty();

        originalSquares = Map.copyOf(
                editor.getPlacedSquares());
    }
}