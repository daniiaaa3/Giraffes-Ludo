package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.CustomBoardEditor.SquareType;
import Model.EasyBoard.BoardCell;

public class CustomBoardEditorTest {

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void newEditorStartsEmpty(GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        assertEquals(difficulty, editor.getDifficulty());
        assertTrue(editor.getPlacedSquares().isEmpty());
        assertFalse(editor.isComplete());
        assertFalse(editor.canUndo());
        assertFalse(editor.canRedo());
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void safeSquareLimitIsEnforced(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        int limit = editor.getLimit(SquareType.SAFE);

        for (int i = 0; i < limit; i++) {

            editor.setSquare(
                    editor.getRules().getEditableCells().get(i),
                    SquareType.SAFE);
        }

        assertEquals(limit,
                editor.getCount(SquareType.SAFE));

        assertEquals(0,
                editor.getRemaining(SquareType.SAFE));

        BoardCell extra =
                editor.getRules().getEditableCells().get(limit);

        assertThrows(
                IllegalArgumentException.class,
                () -> editor.setSquare(extra, SquareType.SAFE));

        assertEquals(limit,
                editor.getCount(SquareType.SAFE));
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void fixedSquaresCannotBeChanged(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        for (BoardCell cell
                : editor.getRules().getFixedCells()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> editor.setSquare(cell, SquareType.SAFE));
        }

        assertTrue(editor.getPlacedSquares().isEmpty());
        assertFalse(editor.canUndo());
    }

    @Test
    void placementAndRemovalUpdateCounts() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.EASY);

        BoardCell cell =
                editor.getRules().getEditableCells().get(0);

        assertTrue(editor.setSquare(cell, SquareType.SAFE));

        assertEquals(SquareType.SAFE,
                editor.getSquareType(cell));

        assertEquals(1, editor.getCount(SquareType.SAFE));

        assertEquals(3, editor.getRemaining(SquareType.SAFE));

        assertTrue(editor.removeSquare(cell));

        assertEquals(SquareType.EMPTY,
                editor.getSquareType(cell));

        assertEquals(0, editor.getCount(SquareType.SAFE));

        assertEquals(4, editor.getRemaining(SquareType.SAFE));
    }

    @Test
    void replacingSquareUpdatesBothCounts() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.MEDIUM);

        BoardCell cell =
                editor.getRules().getEditableCells().get(0);

        editor.setSquare(cell, SquareType.SAFE);

        editor.setSquare(cell, SquareType.SURPRISE);

        assertEquals(0, editor.getCount(SquareType.SAFE));

        assertEquals(1, editor.getCount(SquareType.SURPRISE));

        assertEquals(SquareType.SURPRISE,
                editor.getSquareType(cell));

        assertEquals(1, editor.getPlacedSquares().size());
    }

    @Test
    void questionDifficultiesHaveIndependentLimits() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.MEDIUM);

        BoardCell first =
                editor.getRules().getEditableCells().get(0);

        BoardCell second =
                editor.getRules().getEditableCells().get(1);

        BoardCell third =
                editor.getRules().getEditableCells().get(2);

        editor.setSquare(first, SquareType.QUESTION_EASY);

        editor.setSquare(second, SquareType.QUESTION_EASY);

        assertEquals(0,
                editor.getRemaining(SquareType.QUESTION_EASY));

        assertEquals(2,
                editor.getRemaining(SquareType.QUESTION_MEDIUM));

        assertEquals(2,
                editor.getRemaining(SquareType.QUESTION_HARD));

        assertThrows(
                IllegalArgumentException.class,
                () -> editor.setSquare(
                        third, SquareType.QUESTION_EASY));

        assertTrue(editor.setSquare(
                third, SquareType.QUESTION_HARD));
    }

    @Test
    void undoAndRedoRestorePreviousState() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.EASY);

        BoardCell cell =
                editor.getRules().getEditableCells().get(0);

        editor.setSquare(cell, SquareType.SAFE);

        assertTrue(editor.canUndo());

        assertTrue(editor.undo());

        assertEquals(SquareType.EMPTY,
                editor.getSquareType(cell));

        assertTrue(editor.canRedo());

        assertTrue(editor.redo());

        assertEquals(SquareType.SAFE,
                editor.getSquareType(cell));

        assertFalse(editor.canRedo());
    }

    @Test
    void newEditClearsRedoHistory() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.EASY);

        BoardCell first =
                editor.getRules().getEditableCells().get(0);

        BoardCell second =
                editor.getRules().getEditableCells().get(1);

        editor.setSquare(first, SquareType.SAFE);

        editor.undo();

        assertTrue(editor.canRedo());

        editor.setSquare(second, SquareType.SAFE);

        assertFalse(editor.canRedo());
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void randomizeCreatesValidBoard(
            GameDifficulty difficulty) {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(42));

        assertTrue(editor.isComplete());

        assertTrue(editor.getValidationErrors().isEmpty());

        assertEquals(
                difficulty,
                editor.createTopology().getDifficulty());
    }

    @Test
    void clearCanBeUndone() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.HARD);

        editor.randomize(new Random(42));

        Map<BoardCell, SquareType> original =
                editor.getPlacedSquares();

        assertTrue(editor.clear());

        assertTrue(editor.getPlacedSquares().isEmpty());

        assertFalse(editor.isComplete());

        assertTrue(editor.undo());

        assertEquals(original, editor.getPlacedSquares());

        assertTrue(editor.isComplete());
    }

    @Test
    void incompleteBoardCannotBePlayed() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.HARD);

        assertFalse(editor.isComplete());

        assertThrows(
                IllegalArgumentException.class,
                () -> editor.createTopology());
    }

    @Test
    void savedLayoutCanBeReopened() {

        CustomBoardEditor original =
                new CustomBoardEditor(GameDifficulty.MEDIUM);

        original.randomize(new Random(20));

        CustomBoardEditor loaded =
                new CustomBoardEditor(
                        GameDifficulty.MEDIUM,
                        original.getPlacement());

        assertEquals(
                original.getPlacement(),
                loaded.getPlacement());

        assertTrue(loaded.isComplete());

        assertFalse(loaded.canUndo());

        assertFalse(loaded.canRedo());
    }

    @Test
    void unchangedEditsDoNotCreateHistory() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.EASY);

        BoardCell cell =
                editor.getRules().getEditableCells().get(0);

        assertFalse(editor.removeSquare(cell));

        assertFalse(editor.clear());

        assertFalse(editor.canUndo());

        editor.setSquare(cell, SquareType.SAFE);

        assertFalse(editor.setSquare(cell, SquareType.SAFE));

        assertTrue(editor.undo());

        assertFalse(editor.canUndo());
    }

    @Test
    void placedSquaresAreImmutable() {

        CustomBoardEditor editor =
                new CustomBoardEditor(GameDifficulty.MEDIUM);

        editor.randomize(new Random(8));

        assertThrows(
                UnsupportedOperationException.class,
                () -> editor.getPlacedSquares().clear());
    }
}