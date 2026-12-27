package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Model.CustomBoardEditor;
import Model.CustomBoardEditor.SquareType;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameTheme;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;

class CustomBoardGridUiTest {

    @BeforeAll
    static void initializeJavaFx() throws Exception {

        FxSupport.init();
    }

    private CustomBoardGridView createGrid(
            CustomBoardEditor editor) {

        return new CustomBoardGridView(
                editor,
                GameTheme.CLASSIC_PASTEL);
    }

    private BoardCell firstEditable(
            CustomBoardEditor editor) {

        return editor.getRules()
                .getEditableCells().get(0);
    }

    @Test
    void easyBoardUsesCorrectSize() throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.EASY);

            CustomBoardGridView grid =
                    createGrid(editor);

            assertEquals(15, grid.getBoardSize());
        });
    }

    @Test
    void mediumBoardUsesCorrectSize() throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.MEDIUM);

            CustomBoardGridView grid =
                    createGrid(editor);

            assertEquals(17, grid.getBoardSize());
        });
    }

    @Test
    void hardBoardUsesCorrectSize() throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.HARD);

            CustomBoardGridView grid =
                    createGrid(editor);

            assertEquals(19, grid.getBoardSize());
        });
    }

    @Test
    void onlyEditableSquaresHaveButtons()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameDifficulty difficulty
                    : GameDifficulty.values()) {

                CustomBoardEditor editor =
                        new CustomBoardEditor(difficulty);

                CustomBoardGridView grid =
                        createGrid(editor);

                int count = 0;

                for (int row = 0;
                        row < grid.getBoardSize();
                        row++) {

                    for (int col = 0;
                            col < grid.getBoardSize();
                            col++) {

                        BoardCell cell =
                                new BoardCell(row, col);

                        Button button =
                                grid.getCellButton(cell);

                        assertEquals(
                                editor.getRules()
                                        .isEditable(cell),
                                button != null);

                        if (button != null) {
                            count++;
                        }
                    }
                }

                assertEquals(

                        editor.getRules()
                                .getEditableCells().size(),

                        count);
            }
        });
    }

    @Test
    void fixedSquaresCannotBeSelected()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameDifficulty difficulty
                    : GameDifficulty.values()) {

                CustomBoardEditor editor =
                        new CustomBoardEditor(difficulty);

                CustomBoardGridView grid =
                        createGrid(editor);

                for (BoardCell cell
                        : editor.getRules()
                                .getFixedCells()) {

                    assertNull(
                            grid.getCellButton(cell));
                }
            }
        });
    }

    @Test
    void clickingSquareReportsCorrectCoordinates()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.EASY);

            CustomBoardGridView grid =
                    createGrid(editor);

            BoardCell cell = firstEditable(editor);

            AtomicReference<BoardCell> selected =
                    new AtomicReference<>();

            grid.setOnCellSelected(selected::set);

            grid.getCellButton(cell).fire();

            assertEquals(cell, selected.get());

            assertEquals(
                    SquareType.EMPTY,
                    editor.getSquareType(cell));
        });
    }

    @Test
    void refreshDisplaysAllSquareTypes()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.HARD);

            CustomBoardGridView grid =
                    createGrid(editor);

            BoardCell cell = firstEditable(editor);

            Button button = grid.getCellButton(cell);

            SquareType[] types = {

                    SquareType.SAFE,
                    SquareType.QUESTION_EASY,
                    SquareType.QUESTION_MEDIUM,
                    SquareType.QUESTION_HARD,
                    SquareType.SURPRISE,
                    SquareType.EMPTY
            };

            String[] markers = {

                    "\u2605",
                    "?E",
                    "?M",
                    "?H",
                    "\uD83C\uDF81",
                    ""
            };

            for (int i = 0; i < types.length; i++) {

                editor.setSquare(cell, types[i]);

                grid.refresh();

                assertEquals(
                        markers[i],
                        button.getText());
            }
        });
    }

    @Test
    void refreshPreservesExistingButtons()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.MEDIUM);

            CustomBoardGridView grid =
                    createGrid(editor);

            BoardCell cell = firstEditable(editor);

            Button original = grid.getCellButton(cell);

            editor.setSquare(cell, SquareType.SAFE);

            grid.refresh();

            assertSame(
                    original,
                    grid.getCellButton(cell));
        });
    }

    @Test
    void undoRedoAndClearAreReflectedInTheGrid()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.EASY);

            CustomBoardGridView grid =
                    createGrid(editor);

            BoardCell cell = firstEditable(editor);

            Button button = grid.getCellButton(cell);

            editor.setSquare(cell, SquareType.SAFE);

            grid.refresh();

            assertEquals("\u2605", button.getText());

            assertTrue(editor.undo());

            grid.refresh();

            assertEquals("", button.getText());

            assertTrue(editor.redo());

            grid.refresh();

            assertEquals("\u2605", button.getText());

            editor.clear();

            grid.refresh();

            assertEquals("", button.getText());
        });
    }

    @Test
    void randomizedBoardsAreDisplayedCorrectly()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameDifficulty difficulty
                    : GameDifficulty.values()) {

                CustomBoardEditor editor =
                        new CustomBoardEditor(difficulty);

                CustomBoardGridView grid =
                        createGrid(editor);

                editor.randomize(new Random(42));

                grid.refresh();

                for (BoardCell cell
                        : editor.getRules()
                                .getEditableCells()) {

                    boolean empty =
                            editor.getSquareType(cell)
                                    == SquareType.EMPTY;

                    assertEquals(

                            empty,

                            grid.getCellButton(cell)
                                    .getText().isEmpty());
                }

                assertTrue(editor.isComplete());
            }
        });
    }

    @Test
    void editableSquaresSupportKeyboardFocus()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.HARD);

            CustomBoardGridView grid =
                    createGrid(editor);

            for (BoardCell cell
                    : editor.getRules()
                            .getEditableCells()) {

                Button button = grid.getCellButton(cell);

                assertTrue(button.isFocusTraversable());

                assertNotNull(
                        button.getAccessibleText());

                assertFalse(
                        button.getAccessibleText()
                                .isBlank());
            }
        });
    }

    @Test
    void accessibleDescriptionChangesWithSquareType()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.HARD);

            CustomBoardGridView grid =
                    createGrid(editor);

            BoardCell cell = firstEditable(editor);

            Button button = grid.getCellButton(cell);

            assertTrue(
                    button.getAccessibleText()
                            .contains("Empty square"));

            editor.setSquare(
                    cell, SquareType.QUESTION_HARD);

            grid.refresh();

            assertTrue(
                    button.getAccessibleText()
                            .contains("Hard question square"));
        });
    }

    @Test
    void allThemesAreSupported() throws Exception {

        FxSupport.fx(() -> {

            for (GameTheme theme : GameTheme.values()) {

                CustomBoardEditor editor =
                        new CustomBoardEditor(
                                GameDifficulty.EASY);

                CustomBoardGridView grid =
                        new CustomBoardGridView(
                                editor, theme);

                String expected =
                        GameThemePalette.of(theme).track();

                assertTrue(

                        grid.getCellButton(
                                firstEditable(editor))

                                .getStyle()

                                .contains(expected));
            }
        });
    }

    @Test
    void highContrastUpdatesEditableSquares()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.EASY);

            CustomBoardGridView grid =
                    createGrid(editor);

            Scene scene = new Scene(
                    new StackPane(grid), 600, 600);

            Button button =
                    grid.getCellButton(
                            firstEditable(editor));

            String normalStyle = button.getStyle();

            HighContrast.setEnabled(scene, true);

            assertNotEquals(
                    normalStyle,
                    button.getStyle());

            assertTrue(
                    button.getStyle()
                            .contains("#FFFFFF"));

            HighContrast.setEnabled(scene, false);

            assertEquals(
                    normalStyle,
                    button.getStyle());
        });
    }

    @Test
    void cellsRemainSquareAfterLayout()
            throws Exception {

        FxSupport.fx(() -> {

            CustomBoardEditor editor =
                    new CustomBoardEditor(
                            GameDifficulty.HARD);

            CustomBoardGridView grid =
                    createGrid(editor);

            grid.resize(700, 480);

            grid.layout();

            Button button =
                    grid.getCellButton(
                            firstEditable(editor));

            assertTrue(button.getWidth() > 0);

            assertEquals(

                    button.getWidth(),

                    button.getHeight(),

                    0.01);
        });
    }
}