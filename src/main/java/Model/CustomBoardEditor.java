package Model;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import Model.EasyBoard.BoardCell;
import Model.SpecialSquarePlacementStrategy.Placement;
import Model.SpecialSquarePlacementStrategy.QuestionDifficulty;

/**
 * Manages editable custom-board layouts.
 *
 * Supports placement, replacement, removal, validation,
 * randomization, undo and redo.
 *
 * MVC Component: Model
 * Feature: Custom Board Studio
 */
public final class CustomBoardEditor {

    public enum SquareType {

        EMPTY,
        SAFE,
        QUESTION_EASY,
        QUESTION_MEDIUM,
        QUESTION_HARD,
        SURPRISE
    }

    private static final int MAX_HISTORY = 100;

    private final CustomBoardRules rules;

    private Map<BoardCell, SquareType> squares = Map.of();

    private final Deque<Map<BoardCell, SquareType>> undoHistory =
            new ArrayDeque<>();

    private final Deque<Map<BoardCell, SquareType>> redoHistory =
            new ArrayDeque<>();

    /**
     * Starts with an empty custom board.
     */
    public CustomBoardEditor(GameDifficulty difficulty) {

        rules = CustomBoardRules.forDifficulty(difficulty);
    }

    /**
     * Opens an existing valid layout for editing.
     */
    public CustomBoardEditor(
            GameDifficulty difficulty,
            Placement placement) {

        this(difficulty);

        List<String> errors = rules.validate(placement);

        if (!errors.isEmpty()) {

            throw new IllegalArgumentException(
                    String.join(" ", errors));
        }

        squares = fromPlacement(placement);
    }

    public CustomBoardRules getRules() {
        return rules;
    }

    public GameDifficulty getDifficulty() {
        return rules.getDifficulty();
    }

    /**
     * Returns the current type of a square.
     */
    public SquareType getSquareType(BoardCell cell) {

        Objects.requireNonNull(cell);

        return squares.getOrDefault(
                cell, SquareType.EMPTY);
    }

    /**
     * Immutable snapshot of the currently placed squares.
     */
    public Map<BoardCell, SquareType> getPlacedSquares() {

        return squares;
    }

    public int getCount(SquareType type) {

        Objects.requireNonNull(type);

        if (type == SquareType.EMPTY) {

            return rules.getEditableCells().size()
                    - squares.size();
        }

        return (int) squares.values()
                .stream()
                .filter(value -> value == type)
                .count();
    }

    public int getLimit(SquareType type) {

        Objects.requireNonNull(type);

        return switch (type) {

            case SAFE -> rules.getSafeCount();

            case QUESTION_EASY,
                 QUESTION_MEDIUM,
                 QUESTION_HARD ->
                    rules.getQuestionsPerDifficulty();

            case SURPRISE -> rules.getSurpriseCount();

            case EMPTY -> throw new IllegalArgumentException(
                    "Empty squares have no placement quota.");
        };
    }

    public int getRemaining(SquareType type) {

        return getLimit(type) - getCount(type);
    }

    /**
     * Places, replaces or removes a special square.
     *
     * Invalid operations do not modify the layout
     * or its undo/redo history.
     */
    public boolean setSquare(
            BoardCell cell,
            SquareType type) {

        Objects.requireNonNull(cell);
        Objects.requireNonNull(type);

        if (!rules.isEditable(cell)) {

            throw new IllegalArgumentException(
                    "This square cannot be edited.");
        }

        SquareType previous = getSquareType(cell);

        if (previous == type) {
            return false;
        }

        if (type != SquareType.EMPTY
                && getRemaining(type) <= 0) {

            throw new IllegalArgumentException(
                    "No remaining " + type + " squares.");
        }

        Map<BoardCell, SquareType> next =
                new HashMap<>(squares);

        if (type == SquareType.EMPTY) {

            next.remove(cell);

        } else {

            next.put(cell, type);
        }

        return commit(next);
    }

    public boolean removeSquare(BoardCell cell) {

        return setSquare(cell, SquareType.EMPTY);
    }

    /**
     * Clears all editable special squares.
     */
    public boolean clear() {

        return commit(Map.of());
    }

    /**
     * Creates a complete, valid random arrangement.
     */
    public boolean randomize(Random random) {

        Placement placement =
                rules.randomPlacement(random);

        return commit(fromPlacement(placement));
    }

    private boolean commit(
            Map<BoardCell, SquareType> next) {

        Map<BoardCell, SquareType> immutable =
                Map.copyOf(next);

        if (squares.equals(immutable)) {
            return false;
        }

        rememberCurrent();

        squares = immutable;

        redoHistory.clear();

        return true;
    }

    private void rememberCurrent() {

        undoHistory.push(squares);

        if (undoHistory.size() > MAX_HISTORY) {

            undoHistory.removeLast();
        }
    }

    public boolean canUndo() {

        return !undoHistory.isEmpty();
    }

    public boolean canRedo() {

        return !redoHistory.isEmpty();
    }

    public boolean undo() {

        if (!canUndo()) {
            return false;
        }

        redoHistory.push(squares);

        squares = undoHistory.pop();

        return true;
    }

    public boolean redo() {

        if (!canRedo()) {
            return false;
        }

        rememberCurrent();

        squares = redoHistory.pop();

        return true;
    }

    /**
     * Converts the editable layout into the placement
     * representation used by the existing game.
     */
    public Placement getPlacement() {

        Set<BoardCell> safe = new HashSet<>();

        Set<BoardCell> surprise = new HashSet<>();

        Map<BoardCell, QuestionDifficulty> questions =
                new HashMap<>();

        squares.forEach((cell, type) -> {

            switch (type) {

                case SAFE -> safe.add(cell);

                case SURPRISE -> surprise.add(cell);

                case QUESTION_EASY ->
                    questions.put(
                            cell, QuestionDifficulty.EASY);

                case QUESTION_MEDIUM ->
                    questions.put(
                            cell, QuestionDifficulty.MEDIUM);

                case QUESTION_HARD ->
                    questions.put(
                            cell, QuestionDifficulty.HARD);

                case EMPTY -> {
                    // Empty squares are not stored.
                }
            }
        });

        return new Placement(
                safe,
                questions,
                surprise);
    }

    private static Map<BoardCell, SquareType> fromPlacement(
            Placement placement) {

        Map<BoardCell, SquareType> result =
                new HashMap<>();

        placement.safeSquares().forEach(
                cell -> result.put(cell, SquareType.SAFE));

        placement.surpriseSquares().forEach(
                cell -> result.put(cell, SquareType.SURPRISE));

        placement.questionSquares().forEach((cell, level) -> {

            SquareType type = switch (level) {

                case EASY -> SquareType.QUESTION_EASY;

                case MEDIUM -> SquareType.QUESTION_MEDIUM;

                case HARD -> SquareType.QUESTION_HARD;
            };

            result.put(cell, type);
        });

        return Map.copyOf(result);
    }

    public List<String> getValidationErrors() {

        return rules.validate(getPlacement());
    }

    public boolean isComplete() {

        return getValidationErrors().isEmpty();
    }

    public GameBoardTopology createTopology() {

        return rules.createTopology(getPlacement());
    }
}