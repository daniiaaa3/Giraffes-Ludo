package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.CustomBoardStudioController;

import Model.CustomBoardDefinition;
import Model.CustomBoardEditor.SquareType;
import Model.CustomBoardRepository;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameTheme;

import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.Scene;

class CustomBoardStudioUiTest {

    @TempDir
    Path directory;

    @BeforeAll
    static void initializeJavaFx() throws Exception {

        FxSupport.init();
    }

    private record Fixture(

            CustomBoardStudioController controller,

            Parent root) {
        Fixture {

            new Scene(root, 1280, 720);

            root.applyCss();

            root.layout();
        }

        ButtonBase button(String id) {

            return (ButtonBase)
                    root.lookup("#" + id);
        }

        void click(String id) {

            button(id).fire();
        }

        TextField name() {

            return (TextField)
                    root.lookup("#studio-name");
        }

        Label status() {

            return (Label)
                    root.lookup("#studio-status");
        }

        @SuppressWarnings("unchecked")
        ComboBox<GameDifficulty> difficulty() {

            return (ComboBox<GameDifficulty>)
                    root.lookup("#studio-difficulty");
        }

        CustomBoardGridView grid() {

            return (CustomBoardGridView)
                    root.lookup("#custom-board-grid");
        }

        BoardCell editable(int index) {

            return controller.getEditor()
                    .getRules()
                    .getEditableCells()
                    .get(index);
        }

        void selectCell(int index) {

            grid().getCellButton(
                    editable(index)).fire();
        }
    }

    private Fixture create(
            GameDifficulty difficulty) {

        return create(
                difficulty,
                message -> true,
                () -> {});
    }

    private Fixture create(
            GameDifficulty difficulty,
            Predicate<String> confirm,
            Runnable back) {

        CustomBoardRepository repository =
                new CustomBoardRepository(directory);

        CustomBoardStudioController controller =
                new CustomBoardStudioController(
                        repository,
                        difficulty);

        CustomBoardStudioView view =
                new CustomBoardStudioView(

                        controller,

                        GameTheme.CLASSIC_PASTEL,

                        back,

                        confirm);

        return new Fixture(
                controller, view.getRoot());
    }

    @Test
    void newBoardStartsEmptyWithSaveDisabled()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            assertTrue(
                    f.controller().getEditor()
                            .getPlacedSquares().isEmpty());

            assertTrue(
                    f.button("studio-save").isDisabled());

            assertTrue(
                    f.button("studio-undo").isDisabled());

            assertTrue(
                    f.button("studio-redo").isDisabled());

            assertFalse(f.controller().isDirty());

            assertEquals(15, f.grid().getBoardSize());
        });
    }

    @Test
    void selectingSquareUpdatesModelAndCounter()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            f.selectCell(0);

            assertEquals(

                    SquareType.SAFE,

                    f.controller().getEditor()
                            .getSquareType(f.editable(0)));

            assertTrue(

                    f.button("studio-tool-SAFE")
                            .getText().contains("1 / 4"));

            assertFalse(
                    f.button("studio-undo").isDisabled());

            assertTrue(f.controller().isDirty());
        });
    }

    @Test
    void exceedingQuotaDoesNotChangeLayout()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            for (int i = 0; i < 4; i++) {

                f.selectCell(i);
            }

            f.selectCell(4);

            assertEquals(

                    4,

                    f.controller().getEditor()
                            .getCount(SquareType.SAFE));

            assertEquals(

                    SquareType.EMPTY,

                    f.controller().getEditor()
                            .getSquareType(f.editable(4)));

            assertTrue(

                    f.status().getText()
                            .contains("No remaining"));
        });
    }

    @Test
    void eraserUndoAndRedoWorkTogether()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            f.selectCell(0);

            f.click("studio-tool-EMPTY");

            f.selectCell(0);

            assertEquals(

                    SquareType.EMPTY,

                    f.controller().getEditor()
                            .getSquareType(f.editable(0)));

            f.click("studio-undo");

            assertEquals(

                    SquareType.SAFE,

                    f.controller().getEditor()
                            .getSquareType(f.editable(0)));

            f.click("studio-redo");

            assertEquals(

                    SquareType.EMPTY,

                    f.controller().getEditor()
                            .getSquareType(f.editable(0)));
        });
    }

    @Test
    void randomizeCompletesBoardAndClearResetsIt()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.HARD);

            f.name().setText("My Hard Board");

            f.click("studio-randomize");

            assertTrue(
                    f.controller().getEditor().isComplete());

            assertFalse(
                    f.button("studio-save").isDisabled());

            f.click("studio-clear");

            assertTrue(

                    f.controller().getEditor()
                            .getPlacedSquares().isEmpty());

            assertTrue(
                    f.button("studio-save").isDisabled());

            f.click("studio-undo");

            assertTrue(
                    f.controller().getEditor().isComplete());
        });
    }

    @Test
    void invalidNamesPreventSaving()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.MEDIUM);

            f.click("studio-randomize");

            assertTrue(
                    f.button("studio-save").isDisabled());

            f.name().setText("x".repeat(61));

            assertTrue(
                    f.button("studio-save").isDisabled());

            assertTrue(

                    f.status().getText()
                            .contains("at most 60"));

            f.name().setText("My Board");

            assertFalse(
                    f.button("studio-save").isDisabled());
        });
    }

    @Test
    void saveAndReopenPreserveBoardIdentity()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.HARD);

            f.name().setText("Safari Challenge");

            f.click("studio-randomize");

            f.click("studio-save");

            CustomBoardDefinition saved =

                    f.controller().getSavedBoard()
                            .orElseThrow();

            assertFalse(f.controller().isDirty());

            assertTrue(
                    f.button("studio-save").isDisabled());

            CustomBoardRepository repository =
                    new CustomBoardRepository(directory);

            CustomBoardDefinition loaded =

                    repository.load(saved.id())
                            .orElseThrow();

            assertEquals(saved, loaded);

            CustomBoardStudioController reopened =

                    new CustomBoardStudioController(
                            repository,
                            loaded);

            assertEquals(
                    "Safari Challenge",
                    reopened.getName());

            assertFalse(reopened.isDirty());

            CustomBoardStudioView view =

                    new CustomBoardStudioView(

                            reopened,

                            GameTheme.OCEAN_BREEZE,

                            () -> {},

                            message -> true);

            Fixture second = new Fixture(
                    reopened,
                    view.getRoot());

            second.name().setText(
                    "Safari Challenge Updated");

            second.click("studio-save");

            CustomBoardDefinition updated =

                    repository.load(saved.id())
                            .orElseThrow();

            assertEquals(saved.id(), updated.id());

            assertEquals(
                    saved.createdAt(),
                    updated.createdAt());

            assertEquals(

                    "Safari Challenge Updated",

                    updated.name());

            assertEquals(
                    1, repository.list().boards().size());

            return null;
        });
    }

    @Test
    void unavailableToolsAreDisabledInEasyMode()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            assertTrue(

                    f.button(
                            "studio-tool-QUESTION_EASY")
                            .isDisabled());

            assertTrue(

                    f.button(
                            "studio-tool-QUESTION_MEDIUM")
                            .isDisabled());

            assertTrue(

                    f.button(
                            "studio-tool-QUESTION_HARD")
                            .isDisabled());

            assertTrue(

                    f.button("studio-tool-SURPRISE")
                            .isDisabled());

            f.difficulty().setValue(GameDifficulty.MEDIUM);

            assertFalse(

                    f.button(
                            "studio-tool-QUESTION_EASY")
                            .isDisabled());

            assertFalse(

                    f.button("studio-tool-SURPRISE")
                            .isDisabled());
        });
    }

    @Test
    void cancellingDifficultyChangePreservesLayout()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(

                    GameDifficulty.EASY,

                    message -> false,

                    () -> {});

            f.selectCell(0);

            f.difficulty().setValue(
                    GameDifficulty.HARD);

            assertEquals(

                    GameDifficulty.EASY,

                    f.difficulty().getValue());

            assertEquals(
                    15,
                    f.grid().getBoardSize());

            assertEquals(

                    1,

                    f.controller().getEditor()
                            .getCount(SquareType.SAFE));
        });
    }

    @Test
    void confirmingDifficultyChangeCreatesNewGrid()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create(GameDifficulty.EASY);

            f.selectCell(0);

            f.difficulty().setValue(
                    GameDifficulty.HARD);

            assertEquals(
                    19,
                    f.grid().getBoardSize());

            assertEquals(

                    GameDifficulty.HARD,

                    f.controller().getEditor()
                            .getDifficulty());

            assertTrue(

                    f.controller().getEditor()
                            .getPlacedSquares().isEmpty());

            assertFalse(

                    f.controller().getEditor()
                            .canUndo());

            assertTrue(

                    f.button("studio-tool-SAFE")
                            .getText().contains("0 / 12"));
        });
    }

    @Test
    void unsavedChangesRequireConfirmationBeforeLeaving()
            throws Exception {

        FxSupport.fx(() -> {

            AtomicBoolean allowDiscard =
                    new AtomicBoolean(false);

            AtomicInteger departures =
                    new AtomicInteger();

            Fixture f = create(

                    GameDifficulty.EASY,

                    message -> allowDiscard.get(),

                    departures::incrementAndGet);

            f.selectCell(0);

            f.click("studio-back");

            assertEquals(0, departures.get());

            allowDiscard.set(true);

            f.click("studio-back");

            assertEquals(1, departures.get());
        });
    }

    @Test
    void failedSavePreservesUnsavedDraft()
            throws Exception {

        Path blocked = Files.createFile(
                directory.resolve("blocked"));

        FxSupport.fx(() -> {

            CustomBoardRepository repository =

                    new CustomBoardRepository(blocked);

            CustomBoardStudioController controller =

                    new CustomBoardStudioController(

                            repository,

                            GameDifficulty.HARD);

            CustomBoardStudioView view =

                    new CustomBoardStudioView(

                            controller,

                            GameTheme.CLASSIC_PASTEL,

                            () -> {},

                            message -> true);

            Fixture f = new Fixture(

                    controller,

                    view.getRoot());

            f.name().setText("Unsaved Board");

            f.click("studio-randomize");

            f.click("studio-save");

            assertTrue(controller.isDirty());

            assertTrue(
                    controller.getSavedBoard().isEmpty());

            assertTrue(

                    f.status().getText()
                            .contains("Could not save board"));

            assertFalse(

                    f.button("studio-save").isDisabled());
        });
    }
}