package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import Model.GameDifficulty;
import Model.GameSettings;
import Model.GameState;
import Model.GameTheme;
import Model.SettingsRepository;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.CheckBox;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class KeyboardNavigationUiTest {

    @TempDir
    Path home;

    @BeforeAll
    static void initializeJavaFx() throws Exception {
        FxSupport.init();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxSupport.closeAllWindows();
    }

    private static class Controls {

        final Button roll = new Button("Roll Dice");
        final Button hint = new Button("Smart Hint");
        final Label help = new Label("Keyboard controls");

        final AtomicInteger rolls = new AtomicInteger();
        final AtomicInteger hints = new AtomicInteger();
        final AtomicBoolean busy = new AtomicBoolean();

        final VBox root = new VBox(roll, hint, help);
        final Scene scene = new Scene(root);

        Controls() {
            roll.setOnAction(e -> rolls.incrementAndGet());
            hint.setOnAction(e -> hints.incrementAndGet());

            KeyboardNavigation.install(
                    root, roll, hint, help, busy::get);
        }
    }

    private static void press(Scene scene, KeyCode key) {
        Event.fireEvent(scene.getRoot(),
                new KeyEvent(
                        KeyEvent.KEY_PRESSED,
                        "",
                        "",
                        key,
                        false,
                        false,
                        false,
                        false));
    }

    private static List<Node> selectable(Scene scene) {
        return FxSupport.find(scene.getRoot(),
                node -> node.getStyleClass()
                        .contains("keyboard-selectable-piece"));
    }

    @Test
    void keyboardNavigationIsDisabledByDefault() throws Exception {

        FxSupport.fx(() -> {
            Controls controls = new Controls();

            assertFalse(
                    KeyboardNavigation.isEnabled(controls.scene));

            assertFalse(controls.help.isVisible());
            assertFalse(controls.help.isManaged());

            press(controls.scene, KeyCode.R);
            press(controls.scene, KeyCode.H);

            assertEquals(0, controls.rolls.get());
            assertEquals(0, controls.hints.get());
        });
    }

    @Test
    void keyboardShortcutsActivateRollAndHint() throws Exception {

        FxSupport.fx(() -> {
            Controls controls = new Controls();

            KeyboardNavigation.setEnabled(controls.scene, true);

            assertTrue(controls.help.isVisible());
            assertTrue(controls.help.isManaged());

            press(controls.scene, KeyCode.R);
            press(controls.scene, KeyCode.H);

            assertEquals(1, controls.rolls.get());
            assertEquals(1, controls.hints.get());

            KeyboardNavigation.setEnabled(controls.scene, false);

            press(controls.scene, KeyCode.R);
            press(controls.scene, KeyCode.H);

            assertEquals(1, controls.rolls.get());
            assertEquals(1, controls.hints.get());

            assertFalse(controls.help.isVisible());
        });
    }

    @Test
    void disabledButtonsCannotBeActivatedByKeyboard()
            throws Exception {

        FxSupport.fx(() -> {
            Controls controls = new Controls();

            KeyboardNavigation.setEnabled(controls.scene, true);

            controls.roll.setDisable(true);
            controls.hint.setDisable(true);

            press(controls.scene, KeyCode.R);
            press(controls.scene, KeyCode.H);

            assertEquals(0, controls.rolls.get());
            assertEquals(0, controls.hints.get());
        });
    }

    @Test
    void keyboardInputIsBlockedDuringAnimation()
            throws Exception {

        FxSupport.fx(() -> {
            Controls controls = new Controls();

            KeyboardNavigation.setEnabled(controls.scene, true);
            controls.busy.set(true);

            press(controls.scene, KeyCode.R);
            press(controls.scene, KeyCode.H);

            assertEquals(0, controls.rolls.get());
            assertEquals(0, controls.hints.get());

            controls.busy.set(false);

            press(controls.scene, KeyCode.R);

            assertEquals(1, controls.rolls.get());
        });
    }

    @Test
    void onlyLegalPiecesBecomeKeyboardSelectableAcrossThemes()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameTheme theme : GameTheme.values()) {

                for (GameDifficulty difficulty :
                        GameDifficulty.values()) {

                    GameState state = GameState.forDifficulty(
                            GameplayFixture.PLAYERS,
                            new Random(123),
                            difficulty);

                    GameplayView view =
                            new GameplayView(state, theme);

                    Scene scene = new Scene(view.getRoot());

                    try {
                        KeyboardNavigation.setEnabled(scene, true);

                        view.setSelectablePieces(List.of());
                        view.updateBoard(state);

                        assertTrue(selectable(scene).isEmpty());

                        if (difficulty == GameDifficulty.EASY) {
                            state.recordRoll(
                                    state.getActivePlayer(), 6);
                        } else {
                            state.recordAdvancedRoll(
                                    state.getActivePlayer(), 6, 1);
                        }

                        var legal = state.getSelectablePieces();

                        assertFalse(legal.isEmpty());

                        view.setSelectablePieces(legal);
                        view.updateBoard(state);

                        List<Node> pieces = selectable(scene);

                        assertEquals(legal.size(), pieces.size());

                        assertTrue(pieces.stream()
                                .allMatch(Node::isFocusTraversable));

                        KeyboardNavigation.setEnabled(scene, false);

                        assertTrue(pieces.stream()
                                .noneMatch(Node::isFocusTraversable));

                        view.setSelectablePieces(List.of());
                        view.updateBoard(state);

                        assertTrue(selectable(scene).isEmpty());

                    } finally {
                        view.stopTimer();
                        scene.setRoot(new StackPane());
                    }
                }
            }
        });
    }

    @Test
    void keyboardCanPerformARealLegalMove() throws Exception {

        GameplayFixture game = new GameplayFixture(
                GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(6),
                2);

        try {
            FxSupport.fx(() -> {
                KeyboardNavigation.setEnabled(game.scene, true);

                Stage stage = new Stage();
                stage.setScene(game.scene);
                stage.show();

                press(game.scene, KeyCode.R);
            });

            FxSupport.waitUntil(
                    "keyboard dice roll",
                    () -> game.state.isAwaitingMove()
                            && !selectable(game.scene).isEmpty(),
                    8000);

            game.waitIdle();

            FxSupport.fx(() -> {
                game.view.getMainMenuButton().requestFocus();
                press(game.scene, KeyCode.RIGHT);
            });

            FxSupport.waitUntil(
                    "keyboard piece focus",
                    () -> selectable(game.scene)
                            .contains(game.scene.getFocusOwner()),
                    8000);

            FxSupport.fx(() ->
                    press(game.scene, KeyCode.ENTER));

            game.waitIdle();

            FxSupport.fx(() -> {

                long released = game.state
                        .getPieces(game.state.getPlayers().get(0))
                        .stream()
                        .filter(piece -> !piece.isInCastle())
                        .count();

                assertEquals(1, released);
                assertEquals(game.expected(), game.displayed());
            });

        } finally {
            FxSupport.fx(() -> {
                game.view.stopTimer();
                game.scene.setRoot(new StackPane());
            });
        }
    }

    @Test
    void arrowKeysCycleThroughLegalPieces() throws Exception {

        GameplayFixture game = new GameplayFixture(
                GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(6),
                2);

        try {
            FxSupport.fx(() -> {
                KeyboardNavigation.setEnabled(game.scene, true);

                Stage stage = new Stage();
                stage.setScene(game.scene);
                stage.show();
            });

            assertEquals(6, game.roll());

            FxSupport.waitUntil(
                    "selectable pieces",
                    () -> selectable(game.scene).size() == 4,
                    8000);

            FxSupport.fx(() -> {

                game.view.getMainMenuButton().requestFocus();

                press(game.scene, KeyCode.RIGHT);

                Node first = game.scene.getFocusOwner();

                assertTrue(selectable(game.scene).contains(first));

                Set<Node> visited = new HashSet<>();
                visited.add(first);

                for (int i = 0; i < 3; i++) {
                    press(game.scene, KeyCode.RIGHT);

                    Node focused = game.scene.getFocusOwner();

                    assertTrue(
                            selectable(game.scene).contains(focused));

                    visited.add(focused);
                }

                assertEquals(4, visited.size());

                Node last = game.scene.getFocusOwner();

                press(game.scene, KeyCode.RIGHT);

                assertSame(first, game.scene.getFocusOwner());

                press(game.scene, KeyCode.LEFT);

                assertSame(last, game.scene.getFocusOwner());

                assertTrue(game.state.isAwaitingMove());

                assertTrue(game.state
                        .getPieces(game.state.getPlayers().get(0))
                        .stream()
                        .allMatch(piece -> piece.isInCastle()));
            });

        } finally {
            FxSupport.fx(() -> {
                game.view.stopTimer();
                game.scene.setRoot(new StackPane());
            });
        }
    }

    @Test
    void keyboardPreferenceIsAppliedAfterRestart()
            throws Exception {

        String previousHome = System.getProperty("user.home");

        try {
            System.setProperty("user.home", home.toString());

            SettingsRepository repository =
                    new SettingsRepository(
                            home.resolve(".giraffes-ludo")
                                    .resolve("settings.properties"));

            repository.save(GameSettings.defaults());

            Scene scene = launch();

            FxSupport.fx(() -> {

                assertFalse(KeyboardNavigation.isEnabled(scene));

                Button settings = (Button) scene.getRoot()
                        .lookup("#settings-button");

                assertNotNull(settings);
                settings.fire();
            });

            FxSupport.settle(scene);

            FxSupport.fx(() -> {
                CheckBox keyboard = (CheckBox) scene.getRoot()
                        .lookup("#accessibility-keyboard-navigation");

                assertNotNull(keyboard);

                keyboard.fire();

                assertTrue(KeyboardNavigation.isEnabled(scene));
            });

            assertTrue(repository.load()
                    .accessibility().keyboardNavigation());

            FxSupport.closeAllWindows();

            Scene reopened = launch();

            FxSupport.fx(() ->
                    assertTrue(
                            KeyboardNavigation.isEnabled(reopened)));

        } finally {
            FxSupport.closeAllWindows();

            FxSupport.fx(() -> Motion.setUserFactor(1.0));

            System.setProperty("user.home", previousHome);
        }
    }

    private Scene launch() throws Exception {

        return FxSupport.fx(() -> {
            Stage stage = new Stage();
            new LudoApplication().start(stage);
            return stage.getScene();
        });
    }
}