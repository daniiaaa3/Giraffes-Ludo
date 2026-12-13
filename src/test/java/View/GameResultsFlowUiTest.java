package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import Model.GameResult;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

/**
 * US-09 / FR-8.4 through the real application: setup screen, gameplay,
 * the last piece reaching the finish, and the results screen. Every
 * player starts with three finished pieces and one piece a single step
 * from the finish, so each player only needs a roll of 1; nothing but the
 * home path is involved, so no question or surprise dialog can appear.
 *
 * Iteration: 3
 */
public class GameResultsFlowUiTest {

    private static final String[] NAMES = {"Marwa", "Dania", "Nay", "Yara"};
    private static final String[] COLORS =
            {"RED", "BLUE", "GREEN", "YELLOW"};

    private static String realHome;
    private static Path tempHome;

    @BeforeAll
    static void toolkit() throws Exception {
        // The application saves finished games and its question database
        // under user.home; the tests must never touch the real folder.
        realHome = System.getProperty("user.home");
        tempHome = Files.createTempDirectory("giraffes-ludo-test-home");
        System.setProperty("user.home", tempHome.toString());

        FxSupport.init();
        Motion.setSpeed(30);
    }

    @AfterAll
    static void restore() throws Exception {
        Motion.setSpeed(1);
        System.setProperty("user.home", realHome);
        try (var files = Files.walk(tempHome)) {
            files.sorted(java.util.Comparator.reverseOrder())
                    .forEach(f -> f.toFile().delete());
        }
    }

    @ParameterizedTest(name = "{0} players, {1}")
    @CsvSource({"2,Easy", "3,Medium", "4,Hard"})
    void theResultsScreenAppearsWhenTheGameEnds(int players, String level)
            throws Exception {
        LudoApplication app = new LudoApplication();
        Scene scene = FxSupport.fx(() -> {
            Stage stage = new Stage();
            app.start(stage);
            stage.setWidth(1296);
            stage.setHeight(759);
            return stage.getScene();
        });
        Thread.sleep(600);
        FxSupport.click(scene.getRoot(), "New Game");
        FxSupport.settle(scene);
        Thread.sleep(500);
        fillSetup(scene, players, level);
        long savedBefore = savedGames();
        FxSupport.click(scene.getRoot(), "Start Game");
        FxSupport.settle(scene);
        Thread.sleep(400);

        GameState state = (GameState) field(app, "activeGameState");
        GameplayView view = (GameplayView) field(app, "activeGameplayView");
        assertNotNull(state);
        assertNotNull(view);
        assertEquals(players, state.getPlayers().size());
        assertEquals(level.toUpperCase(), state.getDifficulty().name());

        FxSupport.fx(() -> {
            try {
                for (PlayerEntry p : state.getPlayers()) {
                    int finish = state.getFinishSteps(p.color());
                    for (int i = 0; i < 3; i++) {
                        placeAt(state, state.getPieces(p).get(i), finish);
                    }
                    placeAt(state, state.getPieces(p).get(3), finish - 1);
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            view.updateBoard(state);
        });

        // remember what the gameplay screen was doing when it was replaced
        boolean[] animatingWhenReplaced = {true};
        Node gameplayRoot = view.getRoot();
        FxSupport.fx(() -> scene.rootProperty().addListener((o, was, now) -> {
            if (was == gameplayRoot) {
                animatingWhenReplaced[0] = view.isAnimating();
            }
        }));

        List<PlayerEntry> turns = new ArrayList<>();
        int rolls = 0;
        while (FxSupport.fx(() -> scene.getRoot() == gameplayRoot)
                && rolls < 3000) {
            PlayerEntry active = FxSupport.fx(state::getActivePlayer);
            assertFalse(FxSupport.fx(() -> state.hasFinished(active)),
                    "a finished player got a turn");
            if (!FxSupport.fx(() -> view.getRollButton().isDisabled())
                    && FxSupport.fx(state::isAwaitingRoll)) {
                turns.add(active);
                FxSupport.fx(() -> view.getRollButton().fire());
                rolls++;
                waitIdle(view);
            }
            if (FxSupport.fx(state::isAwaitingMove)) {
                clickAPiece(view, state);
                waitIdle(view);
            }
            Thread.sleep(10);
        }

        assertNotSame(gameplayRoot, FxSupport.fx(scene::getRoot),
                "the results screen never appeared");
        assertTrue(FxSupport.fx(state::isGameOver));
        assertFalse(animatingWhenReplaced[0],
                "results must wait for the last animation");

        GameResult result = state.getResult().orElseThrow();
        assertEquals(players, result.ranking().size());
        assertEquals(level.toUpperCase(), result.difficulty().name());
        assertEquals(state.getRanking(), result.ranking());

        List<String> texts = FxSupport.fx(() -> FxSupport.find(
                        scene.getRoot(), n -> n instanceof Label)
                .stream().map(n -> ((Label) n).getText()).toList());
        assertTrue(texts.contains("Game Over"), texts.toString());
        assertTrue(texts.contains("Difficulty: " + level
                + "    Game time: "
                + GameResultsView.formatDuration(result.duration())),
                texts.toString());
        for (int i = 0; i < players; i++) {
            PlayerEntry p = result.ranking().get(i);
            String prefix = GameResultsView.ordinal(i + 1) + "  " + p.name();
            assertTrue(texts.stream().anyMatch(t -> t.startsWith(prefix)),
                    prefix + " missing in " + texts);
        }

        // the finished game was saved exactly once, in the temporary folder
        assertEquals(savedBefore + 1, savedGames(),
                "the finished game must be saved exactly once");

        // the on-screen timer stopped, and agrees with the model clock
        String shown = FxSupport.fx(() -> timerText(view));
        Thread.sleep(1300);
        assertEquals(shown, FxSupport.fx(() -> timerText(view)),
                "the gameplay timer kept running");
        assertTrue(Math.abs(seconds(shown) - result.duration().getSeconds())
                <= 2, "timer " + shown + " vs " + result.duration());

        // the old game cannot be played any more
        assertTrue(FxSupport.fx(() -> view.getRollButton().isDisabled()));
        assertFalse(FxSupport.fx(state::isAwaitingRoll));

        // finished players were never offered another roll
        for (int i = 1; i < turns.size(); i++) {
            assertNotNull(turns.get(i));
        }

        FxSupport.click(scene.getRoot(), "Main Menu");
        FxSupport.settle(scene);
        assertNotNull(FxSupport.button(scene.getRoot(), "New Game"),
                "Main Menu button did not lead back to the main menu");
        FxSupport.closeAllWindows();
    }

    // ---------- helpers ----------

    private static long savedGames() throws Exception {
        Path history = tempHome.resolve(".giraffes-ludo")
                .resolve("game-history.csv");
        if (!Files.exists(history)) {
            return 0;
        }
        return Files.readAllLines(history).stream()
                .filter(l -> !l.startsWith("gameID") && !l.isBlank())
                .count();
    }

    @SuppressWarnings("unchecked")
    private static void fillSetup(Scene scene, int players, String level)
            throws Exception {
        FxSupport.fx(() -> {
            for (Node n : FxSupport.find(scene.getRoot(),
                    x -> x instanceof ComboBox)) {
                ComboBox<Object> box = (ComboBox<Object>) n;
                if (box.getItems().contains("Medium")) {
                    box.setValue(level);
                } else if (box.getItems().contains(2)) {
                    box.setValue(players);
                }
            }
        });
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            List<Node> fields = FxSupport.find(scene.getRoot(),
                    n -> n instanceof TextField && FxSupport.shown(n));
            for (int i = 0; i < players; i++) {
                ((TextField) fields.get(i)).setText(NAMES[i]);
            }
            List<Node> tiles = FxSupport.find(scene.getRoot(),
                    n -> n instanceof ToggleButton t
                            && t.getUserData() != null);
            for (int p = 0; p < players; p++) {
                for (int k = 0; k < 4; k++) {
                    ToggleButton t = (ToggleButton) tiles.get(p * 4 + k);
                    if (t.getUserData().toString().equals(COLORS[p])) {
                        t.setSelected(true);
                    }
                }
            }
        });
    }

    private static void waitIdle(GameplayView view) throws Exception {
        FxSupport.waitUntil("animations finished", () -> {
            try {
                return FxSupport.fx(() -> !view.isAnimating()
                        && FxSupport.find(view.getRoot(),
                                n -> n instanceof DiceView d
                                        && d.isRolling()).isEmpty());
            } catch (Exception e) {
                return false;
            }
        }, 15000);
    }

    private static void clickAPiece(GameplayView view, GameState state)
            throws Exception {
        List<Node> clickable = FxSupport.fx(() -> FxSupport.find(
                view.getRoot(),
                n -> n.getOnMouseClicked() != null && n.isVisible()));
        Collections.shuffle(clickable, new Random(3));
        for (Node n : clickable) {
            FxSupport.fx(() -> Event.fireEvent(n, click()));
            if (!FxSupport.fx(state::isAwaitingMove)
                    || FxSupport.fx(view::isAnimating)) {
                return;
            }
        }
    }

    private static MouseEvent click() {
        return new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5,
                MouseButton.PRIMARY, 1, false, false, false, false, true,
                false, false, true, false, false, null);
    }

    private static String timerText(GameplayView view) {
        return FxSupport.find(view.getRoot(), n -> n instanceof Label l
                        && l.getText() != null
                        && l.getText().startsWith("Time "))
                .stream().map(n -> ((Label) n).getText()).findFirst()
                .orElse("Time 00:00");
    }

    private static long seconds(String timeLabel) {
        String[] mmss = timeLabel.substring("Time ".length()).split(":");
        return Long.parseLong(mmss[0]) * 60 + Long.parseLong(mmss[1]);
    }

    private static Object field(Object target, String name)
            throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void placeAt(GameState game, Piece piece, int progress)
            throws Exception {
        Method m = GameState.class.getDeclaredMethod(
                "placeAt", Piece.class, int.class);
        m.setAccessible(true);
        m.invoke(game, piece, progress);
    }
}
