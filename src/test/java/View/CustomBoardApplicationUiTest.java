package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.CustomBoardDefinition;
import Model.CustomBoardEditor;
import Model.CustomBoardRepository;
import Model.GameDifficulty;
import Model.GameState;
import Model.GameSetup.PlayerColor;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

class CustomBoardApplicationUiTest {

    @TempDir
    Path home;

    private String previousHome;
    private LudoApplication application;

    @BeforeAll
    static void initializeJavaFx() throws Exception {

        FxSupport.init();
    }

    @BeforeEach
    void isolateStorage() {

        previousHome =
                System.getProperty("user.home");

        System.setProperty(

                "user.home",

                home.toString());
    }

    @AfterEach
    void restoreStorage() throws Exception {

        try {

            FxSupport.closeAllWindows();

        } finally {

            System.setProperty(

                    "user.home",

                    previousHome);
        }
    }

    private Scene launch() throws Exception {

        Scene scene = FxSupport.fx(() -> {

            Stage stage = new Stage();

            application = new LudoApplication();
            application.start(stage);

            return stage.getScene();
        });

        FxSupport.settle(scene);

        return scene;
    }

    private CustomBoardRepository repository() {

        return new CustomBoardRepository(

                home.resolve(".giraffes-ludo")
                        .resolve("custom-boards"));
    }

    private void click(
            Scene scene,
            String id) throws Exception {

        FxSupport.fx(() -> {

            Button button = (Button)

                    scene.getRoot().lookup("#" + id);

            assertNotNull(button, id);

            assertFalse(button.isDisabled(), id);

            button.fire();
        });

        FxSupport.settle(scene);
    }

    private void setName(

            Scene scene,

            String name) throws Exception {

        FxSupport.fx(() -> {

            TextField field = (TextField)

                    scene.getRoot().lookup("#studio-name");

            field.setText(name);
        });
    }

    @Test
    void mainMenuOpensCustomBoardLibrary()
            throws Exception {

        Scene scene = launch();

        click(scene, "custom-board-button");

        FxSupport.fx(() -> {

            assertEquals(

                    "custom-board-library",

                    scene.getRoot().getId());

            assertNotNull(

                    scene.getRoot().lookup(
                            "#library-create"));
        });

        click(scene, "library-back");

        FxSupport.fx(() -> {

            assertNotNull(

                    scene.getRoot().lookup(
                            "#custom-board-button"));
        });
    }

    @Test
    void createBoardOpensTheRealStudio()
            throws Exception {

        Scene scene = launch();

        click(scene, "custom-board-button");

        click(scene, "library-create");

        FxSupport.fx(() -> {

            assertEquals(

                    "custom-board-studio",

                    scene.getRoot().getId());

            CustomBoardGridView grid =

                    (CustomBoardGridView)

                            scene.getRoot().lookup(
                                    "#custom-board-grid");

            assertNotNull(grid);

            assertEquals(
                    15, grid.getBoardSize());
        });
    }

    @Test
    void creatingAndSavingBoardReturnsToLibrary()
            throws Exception {

        Scene scene = launch();

        click(scene, "custom-board-button");

        click(scene, "library-create");

        setName(scene, "My Custom Board");

        click(scene, "studio-randomize");

        click(scene, "studio-save");

        assertEquals(

                1,

                repository().list().boards().size());

        assertEquals(

                "My Custom Board",

                repository().list().boards()
                        .get(0).name());

        click(scene, "studio-back");

        FxSupport.fx(() -> {

            assertEquals(

                    "custom-board-library",

                    scene.getRoot().getId());

            assertFalse(

                    ((Button) scene.getRoot()
                            .lookup("#library-edit"))
                            .isDisabled());
        });
    }

    @Test
    void editingSavedBoardKeepsOriginalIdentity()
            throws Exception {

        CustomBoardEditor editor =

                new CustomBoardEditor(
                        GameDifficulty.HARD);

        editor.randomize(new Random(42));

        CustomBoardDefinition original =

                CustomBoardDefinition.create(

                        "Original Board",

                        editor);

        repository().save(original);

        Scene scene = launch();

        click(scene, "custom-board-button");

        click(scene, "library-edit");

        FxSupport.fx(() -> {

            TextField name = (TextField)

                    scene.getRoot().lookup("#studio-name");

            assertEquals(

                    "Original Board",

                    name.getText());
        });

        setName(scene, "Updated Board");

        click(scene, "studio-save");

        CustomBoardDefinition updated =

                repository().load(original.id())
                        .orElseThrow();

        assertEquals(

                original.id(),

                updated.id());

        assertEquals(

                original.placement(),

                updated.placement());

        assertEquals(

                "Updated Board",

                updated.name());

        assertEquals(

                1,

                repository().list().boards().size());
    }

    @Test
    void leavingEmptyDraftDoesNotCreateSavedBoard()
            throws Exception {

        Scene scene = launch();

        click(scene, "custom-board-button");

        click(scene, "library-create");

        click(scene, "studio-back");

        assertTrue(

                repository().list().boards().isEmpty());

        FxSupport.fx(() -> {

            assertEquals(

                    "custom-board-library",

                    scene.getRoot().getId());
        });
    }

    @Test
    void savedBoardRemainsAvailableAfterRestart()
            throws Exception {

        Scene first = launch();

        click(first, "custom-board-button");

        click(first, "library-create");

        setName(first, "Persistent Board");

        click(first, "studio-randomize");

        click(first, "studio-save");

        FxSupport.closeAllWindows();

        Scene second = launch();

        click(second, "custom-board-button");

        assertEquals(

                1,

                repository().list().boards().size());

        click(second, "library-edit");

        FxSupport.fx(() -> {

            TextField name = (TextField)

                    second.getRoot().lookup("#studio-name");

            assertEquals(

                    "Persistent Board",

                    name.getText());
        });
    }
    private CustomBoardDefinition savePlayableBoard(
            GameDifficulty difficulty) throws Exception {

        CustomBoardEditor editor =
                new CustomBoardEditor(difficulty);

        editor.randomize(new Random(42));

        CustomBoardDefinition board =
                CustomBoardDefinition.create(
                        "Playable Board", editor);

        repository().save(board);

        return board;
    }

    @Test
    void playButtonDisabledWhenLibraryIsEmpty()
            throws Exception {

        Scene scene = launch();

        click(scene, "custom-board-button");

        FxSupport.fx(() -> {

            Button play = (Button)
                    scene.getRoot().lookup("#library-play");

            assertNotNull(play);
            assertTrue(play.isVisible());
            assertTrue(play.isDisabled());
        });
    }

    @Test
    void playButtonDisabledWhenNoBoardMatchesSearch()
            throws Exception {

        savePlayableBoard(GameDifficulty.MEDIUM);

        Scene scene = launch();

        click(scene, "custom-board-button");

        FxSupport.fx(() -> {

            Button play = (Button)
                    scene.getRoot().lookup("#library-play");

            assertFalse(play.isDisabled());

            TextField search = (TextField)
                    scene.getRoot().lookup("#library-search");

            search.setText("No matching board");

            assertTrue(play.isDisabled());

            search.clear();

            assertFalse(play.isDisabled());
        });
    }

    @Test
    void customSetupLocksDifficultyAndReturnsToLibrary()
            throws Exception {

        savePlayableBoard(GameDifficulty.MEDIUM);

        Scene scene = launch();

        click(scene, "custom-board-button");
        click(scene, "library-play");

        FxSupport.fx(() -> {

            assertEquals(
                    "custom-board-setup",
                    scene.getRoot().getId());

            ComboBox<?> difficulty = (ComboBox<?>)
                    scene.getRoot()
                            .lookup("#custom-board-difficulty");

            assertNotNull(difficulty);
            assertTrue(difficulty.isDisabled());
            assertEquals("Medium", difficulty.getValue());

            Label name = (Label)
                    scene.getRoot()
                            .lookup("#custom-board-setup-name");

            assertTrue(name.getText().contains(
                    "Playable Board"));
        });

        click(scene, "back-to-custom-boards");

        FxSupport.fx(() ->

            assertEquals(
                    "custom-board-library",
                    scene.getRoot().getId())
        );
    }

    private void startAndVerifyCustomGame(
            GameDifficulty difficulty) throws Exception {

        CustomBoardDefinition board =
                savePlayableBoard(difficulty);

        Scene scene = launch();

        click(scene, "custom-board-button");
        click(scene, "library-play");

        FxSupport.fx(() -> {

            var fields = FxSupport.find(
                    scene.getRoot(),
                    node -> node instanceof TextField
                            && FxSupport.shown(node));

            assertEquals(2, fields.size());

            ((TextField) fields.get(0)).setText("Nay");
            ((TextField) fields.get(1)).setText("Yara");

            var tiles = FxSupport.find(
                    scene.getRoot(),
                    node -> node instanceof ToggleButton
                            && node.getUserData() != null);

            for (int i = 0; i < 4; i++) {

                ToggleButton tile =
                        (ToggleButton) tiles.get(i);

                if (tile.getUserData() == PlayerColor.RED) {
                    tile.setSelected(true);
                }
            }

            for (int i = 4; i < 8; i++) {

                ToggleButton tile =
                        (ToggleButton) tiles.get(i);

                if (tile.getUserData() == PlayerColor.BLUE) {
                    tile.setSelected(true);
                }
            }
        });

        click(scene, "start-custom-board-button");

        var field = LudoApplication.class
                .getDeclaredField("activeGameState");

        field.setAccessible(true);

        GameState state = FxSupport.fx(
                () -> (GameState) field.get(application));

        assertNotNull(state);

        assertEquals(difficulty, state.getDifficulty());

        var expected = board.createTopology();
        var actual = state.getBoardTopology();

        assertEquals(
                expected.getSafeSquares(),
                actual.getSafeSquares());

        assertEquals(
                expected.getQuestionSquares(),
                actual.getQuestionSquares());

        assertEquals(
                expected.getSurpriseSquares(),
                actual.getSurpriseSquares());

        assertEquals(2, state.getPlayers().size());

        FxSupport.fx(() -> {

            assertTrue(scene.getRoot()
                    .getStyleClass().contains("gameplay-root"));

            assertFalse(FxSupport.button(
                    scene.getRoot(), "Roll Dice").isDisabled());

            if (difficulty == GameDifficulty.EASY) {

                assertFalse(FxSupport.find(
                        scene.getRoot(),
                        node -> node instanceof EasyBoardView)
                        .isEmpty());

            } else {

                assertFalse(FxSupport.find(
                        scene.getRoot(),
                        node -> node instanceof AdvancedBoardView)
                        .isEmpty());
            }
        });
    }

    @Test
    void startsCustomEasyGame() throws Exception {

        startAndVerifyCustomGame(GameDifficulty.EASY);
    }

    @Test
    void startsCustomMediumGame() throws Exception {

        startAndVerifyCustomGame(GameDifficulty.MEDIUM);
    }

    @Test
    void startsCustomHardGame() throws Exception {

        startAndVerifyCustomGame(GameDifficulty.HARD);
    }
}