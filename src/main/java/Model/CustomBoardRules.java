package Model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import Model.EasyBoard.BoardCell;
import Model.SpecialSquarePlacementStrategy.Placement;
import Model.SpecialSquarePlacementStrategy.QuestionDifficulty;

/**
 * Defines the editing rules for a custom Ludo board.
 *
 * Reuses the existing board geometry and placement strategy
 * instead of introducing new movement rules.
 *
 * MVC Component: Model
 * Feature: Custom Board Studio
 */
public final class CustomBoardRules {

    private final GameDifficulty difficulty;

    private final List<BoardCell> sharedTrack;
    private final Set<BoardCell> fixedCells;
    private final List<BoardCell> editableCells;

    private final int safeCount;
    private final int questionsPerDifficulty;
    private final int surpriseCount;

    private CustomBoardRules(
            GameDifficulty difficulty,
            List<BoardCell> sharedTrack,
            Set<BoardCell> fixedCells,
            int safeCount,
            int questionsPerDifficulty,
            int surpriseCount) {

        this.difficulty = difficulty;

        this.sharedTrack = List.copyOf(sharedTrack);

        this.fixedCells = Set.copyOf(fixedCells);

        this.editableCells = sharedTrack.stream()
                .filter(cell -> !fixedCells.contains(cell))
                .toList();

        this.safeCount = safeCount;

        this.questionsPerDifficulty = questionsPerDifficulty;

        this.surpriseCount = surpriseCount;
    }

    /**
     * Reads the actual placement requirements from
     * the existing board implementation.
     */
    public static CustomBoardRules forDifficulty(
            GameDifficulty difficulty) {

        Objects.requireNonNull(
                difficulty, "Difficulty is required");

        class RuleCollector
                implements SpecialSquarePlacementStrategy {

            private CustomBoardRules rules;

            @Override
            public Placement place(
                    List<BoardCell> sharedTrack,
                    Set<BoardCell> fixedSquares,
                    int safeCount,
                    int questionsPerDifficulty,
                    int surpriseCount) {

                rules = new CustomBoardRules(
                        difficulty,
                        sharedTrack,
                        fixedSquares,
                        safeCount,
                        questionsPerDifficulty,
                        surpriseCount);

                return new RandomSpecialSquarePlacementStrategy(
                        new Random(0))
                        .place(
                                sharedTrack,
                                fixedSquares,
                                safeCount,
                                questionsPerDifficulty,
                                surpriseCount);
            }
        }

        RuleCollector collector = new RuleCollector();

        new GameBoardTopology(
                difficulty,
                new EasyBoard(),
                collector);

        return Objects.requireNonNull(collector.rules);
    }

    public GameDifficulty getDifficulty() {
        return difficulty;
    }

    public int getBoardSize() {
        return difficulty.getBoardSize();
    }

    public List<BoardCell> getSharedTrack() {
        return sharedTrack;
    }

    public Set<BoardCell> getFixedCells() {
        return fixedCells;
    }

    public List<BoardCell> getEditableCells() {
        return editableCells;
    }

    public int getSafeCount() {
        return safeCount;
    }

    public int getQuestionsPerDifficulty() {
        return questionsPerDifficulty;
    }

    public int getQuestionCount() {
        return questionsPerDifficulty * 3;
    }

    public int getSurpriseCount() {
        return surpriseCount;
    }

    public boolean isEditable(BoardCell cell) {

        return cell != null
                && editableCells.contains(cell);
    }

    /**
     * Generates a valid random layout for this difficulty.
     */
    public Placement randomPlacement(Random random) {

        return new RandomSpecialSquarePlacementStrategy(random)
                .place(
                        sharedTrack,
                        fixedCells,
                        safeCount,
                        questionsPerDifficulty,
                        surpriseCount);
    }

    /**
     * Validates a complete layout before saving or playing.
     *
     * Returns all detected validation problems.
     */
    public List<String> validate(Placement placement) {

        Objects.requireNonNull(
                placement, "Placement is required");

        List<String> errors = new ArrayList<>();

        if (placement.safeSquares().size() != safeCount) {

            errors.add("Expected " + safeCount
                    + " Safe squares.");
        }

        if (placement.surpriseSquares().size()
                != surpriseCount) {

            errors.add("Expected " + surpriseCount
                    + " Surprise squares.");
        }

        for (QuestionDifficulty level
                : QuestionDifficulty.values()) {

            long count = placement.questionSquares()
                    .values()
                    .stream()
                    .filter(value -> value == level)
                    .count();

            if (count != questionsPerDifficulty) {

                errors.add("Expected "
                        + questionsPerDifficulty
                        + " " + level
                        + " Question squares.");
            }
        }

        Set<BoardCell> occupied = new HashSet<>();

        validateCells(
                placement.safeSquares(),
                "Safe",
                occupied,
                errors);

        validateCells(
                placement.questionSquares().keySet(),
                "Question",
                occupied,
                errors);

        validateCells(
                placement.surpriseSquares(),
                "Surprise",
                occupied,
                errors);

        return List.copyOf(errors);
    }

    private void validateCells(
            Set<BoardCell> cells,
            String type,
            Set<BoardCell> occupied,
            List<String> errors) {

        for (BoardCell cell : cells) {

            if (!isEditable(cell)) {

                errors.add(type
                        + " square is not editable: "
                        + cell);
            }

            if (!occupied.add(cell)) {

                errors.add("Square types overlap at "
                        + cell);
            }
        }
    }

    public boolean isValid(Placement placement) {

        return validate(placement).isEmpty();
    }

    /**
     * Builds a playable board without changing
     * the original movement paths.
     */
    public GameBoardTopology createTopology(
            Placement placement) {

        List<String> errors = validate(placement);

        if (!errors.isEmpty()) {

            throw new IllegalArgumentException(
                    String.join(" ", errors));
        }

        return new GameBoardTopology(
                difficulty,
                new EasyBoard(),
                new FixedSpecialSquarePlacementStrategy(
                        placement));
    }
}