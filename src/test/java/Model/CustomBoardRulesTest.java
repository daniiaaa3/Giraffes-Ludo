package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.SpecialSquarePlacementStrategy.Placement;
import Model.SpecialSquarePlacementStrategy.QuestionDifficulty;

public class CustomBoardRulesTest {

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void rulesMatchOriginalBoardRequirements(
            GameDifficulty difficulty) {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        assertEquals(
                difficulty,
                rules.getDifficulty());

        assertEquals(
                difficulty.getBoardSize(),
                rules.getBoardSize());

        switch (difficulty) {

            case EASY -> {

                assertEquals(4, rules.getSafeCount());
                assertEquals(0, rules.getQuestionCount());
                assertEquals(0, rules.getSurpriseCount());
                assertEquals(44,
                        rules.getEditableCells().size());
            }

            case MEDIUM -> {

                assertEquals(8, rules.getSafeCount());
                assertEquals(6, rules.getQuestionCount());
                assertEquals(2, rules.getSurpriseCount());
                assertEquals(104,
                        rules.getEditableCells().size());
            }

            case HARD -> {

                assertEquals(12, rules.getSafeCount());
                assertEquals(9, rules.getQuestionCount());
                assertEquals(3, rules.getSurpriseCount());
                assertEquals(172,
                        rules.getEditableCells().size());
            }
        }

        assertTrue(rules.getFixedCells()
                .stream()
                .noneMatch(rules::isEditable));

        assertEquals(
                rules.getEditableCells().size(),
                new HashSet<>(
                        rules.getEditableCells()).size());
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void validLayoutPreservesOriginalMovementPaths(
            GameDifficulty difficulty) {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        Placement placement =
                rules.randomPlacement(new Random(42));

        assertTrue(rules.isValid(placement));

        GameBoardTopology custom =
                rules.createTopology(placement);

        GameBoardTopology original =
                new GameBoardTopology(difficulty);

        assertEquals(
                placement.safeSquares(),
                custom.getSafeSquares());

        assertEquals(
                placement.surpriseSquares(),
                custom.getSurpriseSquares());

        assertEquals(
                placement.questionSquares().size(),
                custom.getQuestionSquares().size());

        placement.questionSquares().forEach(
                (cell, level) -> assertEquals(
                        GameDifficulty.valueOf(level.name()),
                        custom.getQuestionSquares().get(cell)));

        for (PlayerColor color : PlayerColor.values()) {

            assertEquals(
                    original.getPlayerPath(color),
                    custom.getPlayerPath(color));

            assertEquals(
                    original.getFinishSteps(color),
                    custom.getFinishSteps(color));
        }

        placement.safeSquares().forEach(
                cell -> assertTrue(
                        custom.isProtectedSquare(cell)));

        placement.surpriseSquares().forEach(
                cell -> assertTrue(
                        custom.isProtectedSquare(cell)));
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void fixedSquaresAndInvalidCoordinatesAreRejected(
            GameDifficulty difficulty) {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        Placement valid =
                rules.randomPlacement(new Random(15));

        BoardCell fixed =
                rules.getFixedCells()
                        .iterator().next();

        assertFalse(rules.isEditable(fixed));

        Placement onFixed =
                replaceSafe(valid, fixed);

        assertFalse(rules.isValid(onFixed));

        assertThrows(
                IllegalArgumentException.class,
                () -> rules.createTopology(onFixed));

        BoardCell invalid = new BoardCell(-1, 0);

        assertFalse(rules.isEditable(invalid));

        assertFalse(
                rules.isValid(
                        replaceSafe(valid, invalid)));

        GameBoardTopology topology =
                rules.createTopology(valid);

        List<BoardCell> path =
                topology.getPlayerPath(PlayerColor.RED);

        BoardCell finish = path.get(path.size() - 1);

        assertFalse(rules.isEditable(finish));
    }

    @ParameterizedTest
    @EnumSource(
            value = GameDifficulty.class,
            names = {"MEDIUM", "HARD"})
    void overlappingAndUnbalancedQuestionsAreRejected(
            GameDifficulty difficulty) {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        Placement valid =
                rules.randomPlacement(new Random(22));

        BoardCell safe =
                valid.safeSquares()
                        .iterator().next();

        BoardCell question =
                valid.questionSquares()
                        .keySet().iterator().next();

        Map<BoardCell, QuestionDifficulty> overlapping =
                new HashMap<>(valid.questionSquares());

        QuestionDifficulty level =
                overlapping.remove(question);

        overlapping.put(safe, level);

        Placement invalidOverlap = new Placement(
                valid.safeSquares(),
                overlapping,
                valid.surpriseSquares());

        assertFalse(rules.isValid(invalidOverlap));

        assertTrue(rules.validate(invalidOverlap)
                .stream()
                .anyMatch(error ->
                        error.contains("overlap")));

        Map<BoardCell, QuestionDifficulty> unbalanced =
                new HashMap<>(valid.questionSquares());

        unbalanced.replaceAll(
                (cell, oldLevel) ->
                        QuestionDifficulty.EASY);

        Placement invalidQuestions = new Placement(
                valid.safeSquares(),
                unbalanced,
                valid.surpriseSquares());

        assertFalse(rules.isValid(invalidQuestions));

        assertThrows(
                IllegalArgumentException.class,
                () -> rules.createTopology(
                        invalidQuestions));
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void incompleteLayoutCannotBeUsedForGameplay(
            GameDifficulty difficulty) {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(difficulty);

        Placement empty = new Placement(
                Set.of(),
                Map.of(),
                Set.of());

        assertFalse(rules.isValid(empty));

        assertFalse(rules.validate(empty).isEmpty());

        assertThrows(
                IllegalArgumentException.class,
                () -> rules.createTopology(empty));
    }

    @Test
    void editingRulesAreImmutable() {

        CustomBoardRules rules =
                CustomBoardRules.forDifficulty(
                        GameDifficulty.HARD);

        assertThrows(
                UnsupportedOperationException.class,
                () -> rules.getEditableCells().clear());

        assertThrows(
                UnsupportedOperationException.class,
                () -> rules.getFixedCells().clear());

        assertThrows(
                UnsupportedOperationException.class,
                () -> rules.getSharedTrack().clear());
    }

    private static Placement replaceSafe(
            Placement original,
            BoardCell replacement) {

        Set<BoardCell> safeSquares =
                new HashSet<>(original.safeSquares());

        safeSquares.remove(
                safeSquares.iterator().next());

        safeSquares.add(replacement);

        return new Placement(
                safeSquares,
                original.questionSquares(),
                original.surpriseSquares());
    }
}