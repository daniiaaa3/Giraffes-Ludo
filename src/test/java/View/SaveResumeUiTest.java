package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Model.GameSnapshot;
import Model.GameState;
import Model.SavedGameRepository;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

/**
 * Assignment 7, Bonus 1: real GUI tests of Save Game and Continue Game.
 * The application is started and closed several times to model fully
 * closing and reopening it; all data goes to a temporary user home.
 */
public class SaveResumeUiTest {

    // JavaFX extracts native libraries into the user home and keeps them
    // locked on Windows, so this folder is cleaned up on a best-effort basis
    // instead of with @TempDir.
    private static Path homeRoot;

    private Path home;
    private String previousHome;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-save-ui-");
    }

    @AfterAll
    static void removeHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // Locked JavaFX libraries may remain in the temp folder.
        }
    }

    @BeforeEach
    void isolateUserData() throws Exception {
        home = Files.createTempDirectory(homeRoot, "home-");
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        System.setProperty("user.home", previousHome);
    }

    private Path saveFile() {
        return home.resolve(".giraffes-ludo").resolve("saved-game.properties");
    }

    private static final class Running {
        final LudoApplication app = new LudoApplication();
        Scene scene;
    }

    private static Running launch() throws Exception {
        Running running = new Running();
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            running.app.start(stage);
            running.scene = stage.getScene();
        });
        return running;
    }

    private static GameState activeState(Running r) throws Exception {
        Field field = LudoApplication.class.getDeclaredField("activeGameState");
        field.setAccessible(true);
        return FxSupport.fx(() -> (GameState) field.get(r.app));
    }

    @SuppressWarnings("unchecked")
    private static void startGame(Running r, String difficulty)
            throws Exception {
        Scene scene = r.scene;
        FxSupport.click(scene.getRoot(), "New Game");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            List<Node> combos = FxSupport.find(
                    scene.getRoot(), n -> n instanceof ComboBox);
            ((ComboBox<String>) combos.get(1)).setValue(difficulty);
            List<Node> fields = FxSupport.find(scene.getRoot(),
                    n -> n instanceof TextField && FxSupport.shown(n));
            ((TextField) fields.get(0)).setText("Marwa");
            ((TextField) fields.get(1)).setText("Dania");
            List<Node> tiles = FxSupport.find(scene.getRoot(),
                    n -> n instanceof ToggleButton t && t.getUserData() != null);
            String[] wanted = {"RED", "BLUE"};
            for (int p = 0; p < 2; p++) {
                for (int k = 0; k < 4; k++) {
                    ToggleButton t = (ToggleButton) tiles.get(p * 4 + k);
                    if (t.getUserData().toString().equals(wanted[p])) {
                        t.setSelected(true);
                    }
                }
            }
        });
        FxSupport.click(scene.getRoot(), "Start Game");
        FxSupport.settle(scene);
    }

    private static boolean disabled(Running r, String label) throws Exception {
        return FxSupport.fx(() ->
                FxSupport.button(r.scene.getRoot(), label).isDisable());
    }

    private static boolean movePending(Running r) throws Exception {
        return activeState(r).isAwaitingMove();
    }

    /** Rolls once and waits until the game is stable or needs a move. */
    private static void rollOnce(Running r) throws Exception {
        FxSupport.click(r.scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("roll resolved", () ->
                !FxSupport.button(r.scene.getRoot(), "Save Game").isDisable()
                || activeStateUnchecked(r).isAwaitingMove(),
                10_000);
    }

    private static GameState activeStateUnchecked(Running r) {
        try {
            Field field = LudoApplication.class
                    .getDeclaredField("activeGameState");
            field.setAccessible(true);
            return (GameState) field.get(r.app);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static GameSnapshot withoutClock(GameSnapshot s) {
        return new GameSnapshot(s.difficulty(), s.players(), s.activeIndex(),
                s.finishedPlayers(), s.skippedPlayers(), s.consecutiveSixes(),
                s.bonusRollPending(), s.ranking(), 0, s.pieces(),
                s.safeSquares(), s.surpriseSquares(), s.questionSquares());
    }

    // ------------------------------------------------------------ tests

    @Test
    void continueGameIsDisabledWhenThereIsNoSave() throws Exception {
        Running r = launch();
        FxSupport.fx(() -> {
            Button continueButton =
                    FxSupport.button(r.scene.getRoot(), "Continue Game");
            assertTrue(continueButton.isDisable());
            assertNotNull(continueButton.getTooltip());
        });
    }

    @Test
    void saveGameIsOfferedDuringGameplayAndWritesAValidFile() throws Exception {
        Running r = launch();
        startGame(r, "Medium");
        assertFalse(disabled(r, "Save Game"), "enabled while waiting for a roll");

        FxSupport.click(r.scene.getRoot(), "Save Game");

        assertTrue(Files.isRegularFile(saveFile()));
        SavedGameRepository.LoadResult loaded =
                new SavedGameRepository(saveFile()).load();
        assertEquals(SavedGameRepository.Status.VALID, loaded.status());
        assertEquals(2, loaded.snapshot().players().size());
        assertEquals("Marwa", loaded.snapshot().players().get(0).name());
    }

    @Test
    void saveIsDisabledWhileAMoveIsPending() throws Exception {
        Running r = launch();
        startGame(r, "Easy");
        // Keep rolling until a 6 forces a piece choice.
        for (int i = 0; i < 300 && !movePending(r); i++) {
            rollOnce(r);
        }
        assertTrue(movePending(r),
                "a piece choice should be pending after a six");
        assertTrue(disabled(r, "Save Game"),
                "no saving while a move is waiting for a piece choice");
    }

    @Test
    void closingAndReopeningTheApplicationResumesTheSameGame() throws Exception {
        GameSnapshot beforeClosing = null;
        Running first = null;
        // Play a few turns; retry if a six leaves a move pending.
        for (int attempt = 0; attempt < 25 && beforeClosing == null; attempt++) {
            first = launch();
            startGame(first, "Medium");
            for (int i = 0; i < 4 && !movePending(first); i++) {
                rollOnce(first);
            }
            if (!movePending(first)) {
                beforeClosing = activeState(first).createSnapshot();
            } else {
                FxSupport.closeAllWindows();
            }
        }
        assertNotNull(beforeClosing, "reached a saveable state");
        FxSupport.click(first.scene.getRoot(), "Save Game");

        // Fully close the application, then start a brand-new instance.
        FxSupport.closeAllWindows();
        Running second = launch();
        FxSupport.fx(() -> assertFalse(
                FxSupport.button(second.scene.getRoot(), "Continue Game")
                        .isDisable()));
        FxSupport.click(second.scene.getRoot(), "Continue Game");
        FxSupport.settle(second.scene);

        GameState resumed = activeState(second);
        assertNotNull(resumed, "gameplay screen is showing");
        assertEquals(withoutClock(beforeClosing),
                withoutClock(resumed.createSnapshot()));
        assertFalse(disabled(second, "Roll Dice"));
        assertFalse(disabled(second, "Save Game"));

        // The resumed game plays on normally.
        rollOnce(second);
        assertTrue(movePending(second)
                || !disabled(second, "Save Game"));
    }

    @Test
    void aDamagedSaveGivesAClearErrorAndIsNotDeleted() throws Exception {
        Files.createDirectories(saveFile().getParent());
        Files.writeString(saveFile(), "garbage, not a save");
        Running r = launch();

        Thread click = new Thread(() -> {
            try {
                FxSupport.click(r.scene.getRoot(), "Continue Game");
            } catch (Exception ignored) {
                // the error dialog blocks until it is closed
            }
        });
        click.start();
        FxSupport.waitUntil("damaged-save dialog", () ->
                FxSupport.dialogHasButton(r.scene.getWindow(), "Try Again"),
                8000);
        FxSupport.closeDialogs("Try Again");
        click.join(8000);

        assertEquals("garbage, not a save", Files.readString(saveFile()));
        FxSupport.fx(() -> assertNotNull(
                FxSupport.button(r.scene.getRoot(), "New Game")));
    }

    @Test
    void savingNeverTouchesTheCompletedGameHistory() throws Exception {
        Path history = home.resolve(".giraffes-ludo").resolve("game-history.csv");
        Files.createDirectories(history.getParent());
        String content = "existing history row\n";
        Files.writeString(history, content);

        Running r = launch();
        startGame(r, "Easy");
        FxSupport.click(r.scene.getRoot(), "Save Game");

        assertEquals(content, Files.readString(history));
    }
}
