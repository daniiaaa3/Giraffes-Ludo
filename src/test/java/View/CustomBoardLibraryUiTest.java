package View;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.CustomBoardLibraryController;

import Model.CustomBoardDefinition;
import Model.CustomBoardEditor;
import Model.CustomBoardRepository;
import Model.GameDifficulty;
import Model.GameTheme;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;

class CustomBoardLibraryUiTest {

    @TempDir
    Path directory;

    @BeforeAll
    static void initializeJavaFx() throws Exception {

        FxSupport.init();
    }

    private record Fixture(

            CustomBoardLibraryView view,

            Parent root) {

        Fixture {

            new Scene(root, 1280, 720);

            root.applyCss();

            root.layout();
        }

        Button button(String id) {

            return (Button)
                    root.lookup("#" + id);
        }

        Label label(String id) {

            return (Label)
                    root.lookup("#" + id);
        }

        TextField search() {

            return (TextField)
                    root.lookup("#library-search");
        }

        @SuppressWarnings("unchecked")
        ComboBox<String> difficulty() {

            return (ComboBox<String>)
                    root.lookup("#library-difficulty");
        }

        @SuppressWarnings("unchecked")
        ListView<CustomBoardDefinition> list() {

            return (ListView<CustomBoardDefinition>)

                    root.lookup("#library-board-list");
        }

        CustomBoardGridView preview() {

            return (CustomBoardGridView)
                    root.lookup("#custom-board-grid");
        }
    }

    private CustomBoardDefinition saveBoard(

            String name,

            GameDifficulty difficulty,

            long seconds) throws IOException {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(seconds));

        CustomBoardDefinition board =

                CustomBoardDefinition.create(

                        name,

                        editor,

                        Instant.parse(
                                "2026-01-01T00:00:00Z")

                                .plusSeconds(seconds));

        new CustomBoardRepository(directory)
                .save(board);

        return board;
    }

    private Fixture create() {

        return create(

                GameTheme.CLASSIC_PASTEL,

                () -> {},

                board -> {},

                () -> {});
    }

    private Fixture create(

            GameTheme theme,

            Runnable onCreate,

            Consumer<CustomBoardDefinition> onEdit,

            Runnable onBack) {

        CustomBoardLibraryController controller =

                new CustomBoardLibraryController(

                        new CustomBoardRepository(directory));

        CustomBoardLibraryView view =

                new CustomBoardLibraryView(

                        controller,

                        theme,

                        onCreate,

                        onEdit,

                        onBack);

        return new Fixture(
                view,
                view.getRoot());
    }

    @Test
    void emptyLibraryDisablesEdit()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create();

            assertTrue(
                    f.list().getItems().isEmpty());

            assertTrue(

                    f.button("library-edit").isDisabled());

            assertFalse(

                    f.button("library-create").isDisabled());

            assertNull(f.preview());

            assertEquals(

                    "0 of 0 boards",

                    f.label("library-count").getText());
        });
    }

    @Test
    void savedBoardsAppearInCorrectOrder()
            throws Exception {

        CustomBoardDefinition easy = saveBoard(

                "Easy Board",

                GameDifficulty.EASY,

                1);

        CustomBoardDefinition hard = saveBoard(

                "Hard Board",

                GameDifficulty.HARD,

                2);

        FxSupport.fx(() -> {

            Fixture f = create();

            assertEquals(

                    List.of(hard, easy),

                    f.list().getItems());

            assertEquals(

                    hard,

                    f.list().getSelectionModel()
                            .getSelectedItem());

            assertEquals(
                    19, f.preview().getBoardSize());

            assertFalse(

                    f.button("library-edit").isDisabled());
        });
    }

    @Test
    void searchAndDifficultyFiltersWorkTogether()
            throws Exception {

        saveBoard(
                "Safari Easy",
                GameDifficulty.EASY,
                1);

        CustomBoardDefinition hardSafari = saveBoard(

                "Safari Hard",

                GameDifficulty.HARD,

                2);

        saveBoard(
                "Ocean Hard",
                GameDifficulty.HARD,
                3);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.search().setText("safari");

            f.difficulty().setValue("Hard");

            assertEquals(

                    List.of(hardSafari),

                    f.list().getItems());

            assertEquals(

                    "1 of 3 boards",

                    f.label("library-count").getText());
        });
    }

    @Test
    void selectingBoardUpdatesReadOnlyPreview()
            throws Exception {

        CustomBoardDefinition easy = saveBoard(

                "Easy Board",

                GameDifficulty.EASY,

                1);

        saveBoard(
                "Hard Board",
                GameDifficulty.HARD,
                2);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.list().getSelectionModel().select(easy);

            assertEquals(

                    "Easy Board",

                    f.label("library-selected-name")
                            .getText());

            assertEquals(
                    15, f.preview().getBoardSize());

            assertTrue(
                    f.preview().isMouseTransparent());

            assertTrue(

                    f.preview()
                            .getChildrenUnmodifiable()
                            .stream()

                            .filter(node ->
                                    node instanceof Button)

                            .noneMatch(node ->
                                    node.isFocusTraversable()));
        });
    }

    @Test
    void refreshingKeepsSelectedBoard()
            throws Exception {

        CustomBoardDefinition first = saveBoard(

                "First",

                GameDifficulty.EASY,

                1);

        FxSupport.fx(() -> {

            Fixture f = create();

            saveBoard(

                    "New Board",

                    GameDifficulty.HARD,

                    2);

            f.button("library-refresh").fire();

            assertEquals(
                    2, f.list().getItems().size());

            assertEquals(

                    first,

                    f.list().getSelectionModel()
                            .getSelectedItem());

            assertEquals(
                    15, f.preview().getBoardSize());

            return null;
        });
    }

    @Test
    void createAndBackButtonsInvokeCallbacks()
            throws Exception {

        FxSupport.fx(() -> {

            AtomicInteger created =
                    new AtomicInteger();

            AtomicInteger returned =
                    new AtomicInteger();

            Fixture f = create(

                    GameTheme.CLASSIC_PASTEL,

                    created::incrementAndGet,

                    board -> {},

                    returned::incrementAndGet);

            f.button("library-create").fire();

            f.button("library-back").fire();

            assertEquals(1, created.get());

            assertEquals(1, returned.get());
        });
    }

    @Test
    void editCallbackReceivesSelectedBoard()
            throws Exception {

        CustomBoardDefinition selected = saveBoard(

                "Edit Me",

                GameDifficulty.MEDIUM,

                1);

        FxSupport.fx(() -> {

            AtomicReference<CustomBoardDefinition> result =
                    new AtomicReference<>();

            Fixture f = create(

                    GameTheme.CLASSIC_PASTEL,

                    () -> {},

                    result::set,

                    () -> {});

            f.button("library-edit").fire();

            assertEquals(
                    selected, result.get());
        });
    }

    @Test
    void unreadableFilesDisplayWarning()
            throws Exception {

        saveBoard(
                "Valid Board",
                GameDifficulty.EASY,
                1);

        Files.writeString(

                directory.resolve("broken.board.properties"),

                "invalid");

        FxSupport.fx(() -> {

            Fixture f = create();

            assertEquals(
                    1, f.list().getItems().size());

            assertTrue(

                    f.label("library-status")

                            .getText()

                            .contains("could not be loaded"));
        });
    }

    @Test
    void noMatchingBoardsDisablesEditing()
            throws Exception {

        saveBoard(
                "Safari",
                GameDifficulty.HARD,
                1);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.search().setText("missing");

            assertTrue(
                    f.list().getItems().isEmpty());

            assertTrue(

                    f.button("library-edit").isDisabled());

            assertNull(f.preview());

            f.search().clear();

            assertFalse(

                    f.button("library-edit").isDisabled());

            assertNotNull(f.preview());
        });
    }

    @Test
    void themesAndHighContrastAreSupported()
            throws Exception {

        saveBoard(
                "Theme Board",
                GameDifficulty.HARD,
                1);

        FxSupport.fx(() -> {

            for (GameTheme theme : GameTheme.values()) {

                Fixture f = create(

                        theme,

                        () -> {},

                        board -> {},

                        () -> {});

                String original =
                        f.list().getStyle();

                assertTrue(

                        original.contains(

                                GameThemePalette
                                        .of(theme).surface()));

                HighContrast.setEnabled(

                        f.root().getScene(),

                        true);

                assertTrue(

                        f.list().getStyle().contains(

                                GameThemePalette
                                        .of(theme, true)
                                        .surface()));

                HighContrast.setEnabled(

                        f.root().getScene(),

                        false);

                assertEquals(

                        original,

                        f.list().getStyle());
            }
        });
    }
    @Test
    void managementButtonsDisabledWithoutSelection()
            throws Exception {

        FxSupport.fx(() -> {

            Fixture f = create();

            assertTrue(
                    f.button("library-duplicate").isDisabled());

            assertTrue(
                    f.button("library-delete").isDisabled());
        });
    }

    @Test
    void duplicatingBoardSelectsIndependentCopy()
            throws Exception {

        CustomBoardDefinition original = saveBoard(
                "Safari", GameDifficulty.HARD, 1);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.button("library-duplicate").fire();

            assertEquals(2, f.list().getItems().size());

            CustomBoardDefinition copy =
                    f.list().getSelectionModel()
                            .getSelectedItem();

            assertNotEquals(original.id(), copy.id());

            assertEquals("Safari (copy)", copy.name());

            assertEquals(
                    original.placement(), copy.placement());

            assertEquals(19, f.preview().getBoardSize());

            assertTrue(f.label("library-status")
                    .getText().contains("Board duplicated"));
        });

        assertEquals(
                2,
                new CustomBoardRepository(directory)
                        .list().boards().size());
    }

    @Test
    void cancellingDeletionPreservesBoard()
            throws Exception {

        CustomBoardDefinition original = saveBoard(
                "Keep Board", GameDifficulty.EASY, 1);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.view().setDeleteConfirmation(
                    message -> false);

            f.button("library-delete").fire();

            assertEquals(
                    List.of(original),
                    f.list().getItems());

            assertNotNull(f.preview());
        });

        assertTrue(new CustomBoardRepository(directory)
                .load(original.id()).isPresent());
    }

    @Test
    void confirmedDeletionRemovesOnlySelectedBoard()
            throws Exception {

        CustomBoardDefinition first = saveBoard(
                "First", GameDifficulty.EASY, 1);

        CustomBoardDefinition second = saveBoard(
                "Second", GameDifficulty.MEDIUM, 2);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.view().setDeleteConfirmation(
                    message -> true);

            f.list().getSelectionModel().select(second);

            f.button("library-delete").fire();

            assertEquals(
                    List.of(first), f.list().getItems());

            assertEquals(
                    first,
                    f.list().getSelectionModel()
                            .getSelectedItem());

            assertEquals(15, f.preview().getBoardSize());
        });

        CustomBoardRepository repository =
                new CustomBoardRepository(directory);

        assertTrue(repository.load(first.id()).isPresent());
        assertTrue(repository.load(second.id()).isEmpty());
    }

    @Test
    void deletingLastBoardClearsPreviewAndDisablesActions()
            throws Exception {

        saveBoard("Only Board", GameDifficulty.EASY, 1);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.view().setDeleteConfirmation(
                    message -> true);

            f.button("library-delete").fire();

            assertTrue(f.list().getItems().isEmpty());

            assertNull(f.preview());

            assertTrue(
                    f.button("library-edit").isDisabled());

            assertTrue(
                    f.button("library-duplicate").isDisabled());

            assertTrue(
                    f.button("library-delete").isDisabled());

            assertEquals(
                    "0 of 0 boards",
                    f.label("library-count").getText());
        });
    }

    @Test
    void managementActionsRespectSearchFilters()
            throws Exception {

        saveBoard("Safari", GameDifficulty.MEDIUM, 1);

        FxSupport.fx(() -> {

            Fixture f = create();

            f.search().setText("Safari");

            f.button("library-duplicate").fire();

            assertEquals(2, f.list().getItems().size());

            assertEquals("Safari", f.search().getText());

            f.search().setText("Missing Board");

            assertTrue(
                    f.button("library-duplicate").isDisabled());

            assertTrue(
                    f.button("library-delete").isDisabled());

            f.search().clear();

            assertFalse(
                    f.button("library-duplicate").isDisabled());

            assertFalse(
                    f.button("library-delete").isDisabled());
        });
    }
}