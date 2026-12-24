package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameDifficulty;
import Model.GameEventListener;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.StepsDice;
import Model.TurnTimerOption;
import javafx.animation.Animation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Smart Turn Timer in a real gameplay screen. The countdown is driven by a
 * clock the test moves by hand, so nothing waits for real time.
 */
public class TurnTimerUiTest {

    private static final List<PlayerEntry> PLAYERS =
            GameplayFixture.PLAYERS.subList(0, 2);

    private final AtomicLong clock = new AtomicLong(1_000_000);
    private Scene scene;
    private GameplayView view;
    private GameState state;
    private GameplayController controller;
    private final List<String> timeouts = new CopyOnWriteArrayList<>();

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @AfterEach
    void close() throws Exception {
        FxSupport.fx(() -> {
            if (view != null) {
                view.stopTimer();
            }
        });
        FxSupport.closeAllWindows();
    }

    private void open(GameDifficulty difficulty, TurnTimerOption option,
            Random dice) throws Exception {
        FxSupport.fx(() -> {
            state = GameState.forDifficulty(PLAYERS,
                    GameplayFixture.firstSeat(), difficulty);
            state.setTurnTimer(option, 0);
            view = new GameplayView(state);
            controller = new GameplayController(view, state,
                    new StepsDice(dice), () -> { });
            controller.addEventListener(new GameEventListener() {
                @Override
                public void onTurnTimedOut(PlayerEntry player) {
                    timeouts.add(player.name());
                }
            });
            controller.useTurnTimerClock(clock::get);
            scene = new Scene(view.getRoot(), 1280, 720);
            scene.getStylesheets().add(TurnTimerUiTest.class
                    .getResource("/styles/game.css").toExternalForm());
            scene.getStylesheets().add(TurnTimerUiTest.class
                    .getResource("/styles/theme.css").toExternalForm());
        });
        FxSupport.settle(scene);
        // The first look at the clock only sets the baseline of the turn.
        FxSupport.fx(controller::tickTurnTimer);
    }

    private void open(GameDifficulty difficulty, TurnTimerOption option)
            throws Exception {
        open(difficulty, option, new Random(5));
    }

    /** Moves the hand-driven clock and ticks, like the real 100 ms ticker. */
    private void advance(long millis) throws Exception {
        for (long t = 0; t < millis; t += 100) {
            FxSupport.fx(() -> {
                clock.addAndGet(100);
                controller.tickTurnTimer();
            });
        }
    }

    private String text(String id) throws Exception {
        return FxSupport.fx(() -> ((Label) scene.getRoot()
                .lookup("#" + id)).getText());
    }

    private boolean warning() throws Exception {
        return FxSupport.fx(() -> scene.getRoot().lookup("#turn-timer-panel")
                .getStyleClass().contains("turn-timer-warning"));
    }

    @Test
    void thereIsNoCountdownWhenTheTimerIsOff() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.OFF);
        assertNull(FxSupport.fx(() -> scene.getRoot()
                .lookup("#turn-timer-panel")));
        assertEquals(-1, controller.getTurnTimerRemainingMillis());
        advance(60_000);
        assertEquals(PLAYERS.get(0), state.getActivePlayer(),
                "without a timer nobody is ever skipped");
    }

    @Test
    void theCountdownShowsTheActivePlayerAndTheRemainingTime() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30);
        assertNotNull(FxSupport.fx(() -> scene.getRoot()
                .lookup("#turn-timer-panel")));
        assertEquals(state.getActivePlayer().name(), text("turn-timer-player"));
        assertEquals("0:30", text("turn-timer-time"));
        advance(12_000);
        assertEquals("0:18", text("turn-timer-time"));
        assertFalse(warning());
    }

    @Test
    void aSubtleWarningAppearsWhenTenSecondsRemain() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30);
        advance(19_800);
        assertFalse(warning(), "10.2 s left");
        advance(200);
        assertTrue(warning(), "10 s left");
        assertEquals("Hurry up!", text("turn-timer-state"));
    }

    @Test
    void whenTimeRunsOutTheTurnEndsExactlyOnceOnEveryDifficulty()
            throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            timeouts.clear();
            open(difficulty, TurnTimerOption.SECONDS_30);
            PlayerEntry first = state.getActivePlayer();
            int before = state.getCompletedTurns(first);

            advance(29_900);
            assertEquals(first, state.getActivePlayer(), difficulty.name());
            advance(100);

            assertEquals(List.of(first.name()), timeouts, difficulty.name());
            assertEquals(PLAYERS.get(1), state.getActivePlayer());
            assertEquals(before + 1, state.getCompletedTurns(first),
                    "the timed-out turn counts as one completed turn");
            assertTrue(textContains("Time's up"),
                    "the player is told why the turn ended");
            // The next player has a fresh countdown and is not skipped again.
            advance(5_000);
            assertEquals(PLAYERS.get(1), state.getActivePlayer());
            assertEquals(1, timeouts.size(), difficulty.name());
            // 25.1 s left (the first tick of a turn only sets its baseline),
            // shown rounded up.
            assertEquals("0:26", text("turn-timer-time"));
            assertFalse(warning(), "the warning clears for the next player");
            FxSupport.fx(view::stopTimer);
            FxSupport.closeAllWindows();
        }
    }

    private boolean textContains(String contains) throws Exception {
        return FxSupport.fx(() -> {
            for (Node n : FxSupport.find(scene.getRoot(),
                    x -> x instanceof Label l && l.getText() != null
                            && l.getText().contains(contains))) {
                return true;
            }
            return false;
        });
    }

    @Test
    void theTimeoutSoundIsPlayedOncePerTimedOutTurn() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30);
        java.util.List<Model.SoundEffect> heard = new CopyOnWriteArrayList<>();
        Model.SettingsService service = new Model.SettingsService(
                new Model.SettingsRepository(java.nio.file.Files
                        .createTempFile("timer-sound", ".properties")));
        FxSupport.fx(() -> controller.addEventListener(
                new Model.SoundManager(service,
                        (effect, volume) -> heard.add(effect))));
        advance(30_000);
        advance(3_000);
        assertEquals(List.of(Model.SoundEffect.TURN_TIMEOUT), heard);
    }

    @Test
    void theCountdownIsPausedWhileADialogIsOpenAndResumesExactly()
            throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_60);
        Stage owner = FxSupport.fx(() -> {
            Stage s = new Stage();
            s.setScene(scene);
            s.show();
            return s;
        });
        advance(10_000);
        assertEquals(50_000, controller.getTurnTimerRemainingMillis());

        Stage dialog = FxSupport.fx(() -> {
            Stage d = new Stage();
            d.initOwner(owner);
            d.setScene(new Scene(new StackPane(new Label("A dialog")), 200, 100));
            d.show();
            return d;
        });
        advance(120_000);                          // a very long dialog
        assertEquals(50_000, controller.getTurnTimerRemainingMillis(),
                "nothing is used while a dialog is open");
        assertEquals(PLAYERS.get(0), state.getActivePlayer());
        assertTrue(timeouts.isEmpty());
        assertEquals("Paused", text("turn-timer-state"));

        FxSupport.fx(dialog::close);
        advance(5_000);
        long left = controller.getTurnTimerRemainingMillis();
        assertTrue(left >= 44_900 && left <= 45_100,
                "continues from 50 s, not from a refilled or drained value: "
                        + left);
    }

    @Test
    void theCountdownDoesNotRunWhileTheDiceAreRolling() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30);
        advance(5_000);
        long before = controller.getTurnTimerRemainingMillis();
        FxSupport.fx(() -> {
            FxSupport.button(scene.getRoot(), "Roll Dice").fire();
            // All inside one FX task: the dice animation cannot finish, so
            // the player is "busy" for the whole simulated minute.
            for (int i = 0; i < 600; i++) {
                clock.addAndGet(100);
                controller.tickTurnTimer();
            }
        });
        assertEquals(before, controller.getTurnTimerRemainingMillis());
        assertTrue(timeouts.isEmpty(), "never skipped during a roll");
    }

    @Test
    void anExtraRollStartsAFreshCountdown() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30,
                new GameplayFixture.ScriptedRandom(6, 3));
        advance(12_000);
        assertEquals(18_000, controller.getTurnTimerRemainingMillis());

        FxSupport.click(scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("move due", state::isAwaitingMove, 8000);
        // The player picks the piece that leaves the castle.
        var piece = state.getSelectablePieces().get(0);
        java.lang.reflect.Method select = GameplayController.class
                .getDeclaredMethod("handlePieceSelection", Model.Piece.class);
        select.setAccessible(true);
        FxSupport.fx(() -> select.invoke(controller, piece));
        FxSupport.waitUntil("bonus roll", () -> {
            try {
                return FxSupport.fx(() -> state.isBonusRollPending()
                        && state.isAwaitingRoll() && !view.isAnimating());
            } catch (Exception e) {
                return false;
            }
        }, 8000);

        advance(100);
        advance(100);
        long left = controller.getTurnTimerRemainingMillis();
        assertTrue(left >= 29_700, "a fresh 30 s for the extra roll: " + left);
        assertEquals(PLAYERS.get(0), state.getActivePlayer());
    }

    @Test
    void timeRunningOutBeforeAPieceIsChosenEndsThatMove() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30,
                new GameplayFixture.ScriptedRandom(6));
        FxSupport.click(scene.getRoot(), "Roll Dice");
        FxSupport.waitUntil("move due", state::isAwaitingMove, 8000);
        advance(30_000);

        assertEquals(List.of(PLAYERS.get(0).name()), timeouts);
        assertEquals(PLAYERS.get(1), state.getActivePlayer());
        assertFalse(state.isAwaitingMove());
        assertEquals(0, state.getPendingRoll());
        assertTrue(FxSupport.fx(() -> state.getSelectablePieces().isEmpty()));
    }

    @Test
    void leavingTheScreenStopsTheTicker() throws Exception {
        open(GameDifficulty.EASY, TurnTimerOption.SECONDS_30);
        FxSupport.fx(view::startTimer);
        Field ticker = GameplayView.class.getDeclaredField("turnTicker");
        ticker.setAccessible(true);
        Animation running = (Animation) ticker.get(view);
        assertEquals(Animation.Status.RUNNING,
                FxSupport.fx(running::getStatus));

        FxSupport.fx(() -> scene.setRoot(new StackPane()));   // navigation
        assertEquals(Animation.Status.STOPPED,
                FxSupport.fx(running::getStatus),
                "no countdown may outlive its screen");
    }
}
