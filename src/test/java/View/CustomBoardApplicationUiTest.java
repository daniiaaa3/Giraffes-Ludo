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

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

class CustomBoardApplicationUiTest {

    @TempDir
    Path home;

    private String previousHome;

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

            new LudoApplication().start(stage);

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
}