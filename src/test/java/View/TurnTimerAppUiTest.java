package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.Question;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDifficulty;
import Model.QuestionRepository;
import Model.TurnTimerOption;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

/**
 * The Smart Turn Timer through the whole application: Player Setup, the
 * default in Settings, Save and Resume, Challenge Mode with a real question
 * dialog, and the screens that must stay independent of it.
 */
public class TurnTimerAppUiTest {

    private static Path homeRoot;
    private String previousHome;
    private Path home;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-timer-ui-");
    }

    @AfterAll
    static void cleanHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // Extracted JavaFX libraries may stay locked on Windows.
        }
    }

    @BeforeEach
    void isolate() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory(homeRoot, "home-");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        System.setProperty("user.home", previousHome);
    }

    private Path data() {
        return home.resolve(".giraffes-ludo");
    }

    private void saveDefaultTimer(TurnTimerOption option) throws Exception {
        Files.createDirectories(data());
        Files.writeString(data().resolve("settings.properties"),
                "settings.version=1\nturn.timer=" + option.name() + "\n");
    }

    private static final class Running {
        final LudoApplication app = new LudoApplication();
        Stage stage;
        Scene scene;
    }

    private static Running launch() throws Exception {
        Running r = new Running();
        FxSupport.fx(() -> {
            r.stage = new Stage();
            r.app.start(r.stage);
            r.scene = r.stage.getScene();
        });
        return r;
    }

    private static Object field(Running r, String name) throws Exception {
        Field f = LudoApplication.class.getDeclaredField(name);
        f.setAccessible(true);
        return FxSupport.fx(() -> f.get(r.app));
    }

    private static GameState state(Running r) throws Exception {
        return (GameState) field(r, "activeGameState");
    }

    private static GameplayController controller(Running r) throws Exception {
        return (GameplayController) field(r, "activeController");
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<String> timerChoice(Running r) throws Exception {
        return FxSupport.fx(() -> (ComboBox<String>) r.scene.getRoot()
                .lookup("#turn-timer-choice"));
    }

    @SuppressWarnings("unchecked")
    private static void startMatch(Running r, String timerLabel)
            throws Exception {
        Scene scene = r.scene;
        FxSupport.click(scene.getRoot(), "New Game");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            if (timerLabel != null) {
                ((ComboBox<String>) scene.getRoot()
                        .lookup("#turn-timer-choice")).setValue(timerLabel);
            }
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

    private static boolean hasPanel(Running r) throws Exception {
        return FxSupport.fx(() -> r.scene.getRoot()
                .lookup("#turn-timer-panel") != null);
    }

    private static void advance(GameplayController c, AtomicLong clock,
            long millis) throws Exception {
        for (long t = 0; t < millis; t += 100) {
            FxSupport.fx(() -> {
                clock.addAndGet(100);
                c.tickTurnTimer();
            });
        }
    }

    @Test
    void setupOffersTheFourOptionsAndStartsOnTheSettingsDefault()
            throws Exception {
        saveDefaultTimer(TurnTimerOption.SECONDS_60);
        Running r = launch();
        FxSupport.click(r.scene.getRoot(), "New Game");
        FxSupport.settle(r.scene);

        ComboBox<String> choice = timerChoice(r);
        assertNotNull(choice);
        assertEquals(List.of("Off", "30 seconds", "60 seconds", "90 seconds"),
                FxSupport.fx(() -> List.copyOf(choice.getItems())));
        assertEquals("60 seconds", FxSupport.fx(choice::getValue),
                "starts on the default chosen in Settings");
    }

    @Test
    void theChosenLimitReachesTheMatchAndTheCountdownIsShown() throws Exception {
        Running r = launch();
        startMatch(r, "30 seconds");
        assertEquals(30, state(r).getTurnTimerSeconds());
        assertTrue(hasPanel(r));
        assertEquals("0:30", FxSupport.fx(() -> ((Label) r.scene.getRoot()
                .lookup("#turn-timer-time")).getText()));
    }

    @Test
    void aMatchWithTheTimerOffHasNoCountdown() throws Exception {
        Running r = launch();
        startMatch(r, "Off");
        assertEquals(0, state(r).getTurnTimerSeconds());
        assertFalse(hasPanel(r));
    }

    @Test
    void aNewGameStartsWithThirtySecondsWithoutAnySetting() throws Exception {
        Running r = launch();                         // no saved preferences
        startMatch(r, null);                          // player changes nothing
        assertEquals(30, state(r).getTurnTimerSeconds());
        assertTrue(hasPanel(r), "the countdown shows as soon as play starts");
        assertEquals("0:30", FxSupport.fx(() -> ((Label) r.scene.getRoot()
                .lookup("#turn-timer-time")).getText()));
    }

    @Test
    void challengeModeAlsoStartsWithThirtySecondsByDefault() throws Exception {
        Running r = launch();                         // no saved preferences
        FxSupport.click(r.scene.getRoot(), "Challenge Mode");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> ((Button) r.scene.getRoot()
                .lookup("#start-quiz-master")).fire());
        FxSupport.settle(r.scene);
        assertEquals(30, state(r).getTurnTimerSeconds());
        assertTrue(hasPanel(r));
    }

    @Test
    void aSavedOffPreferenceIsRespected() throws Exception {
        saveDefaultTimer(TurnTimerOption.OFF);
        Running r = launch();
        startMatch(r, null);
        assertEquals(0, state(r).getTurnTimerSeconds());
        assertFalse(hasPanel(r));
    }

    @Test
    void theCountdownRestartsAtThirtySecondsForEachPlayersTurn() throws Exception {
        Running r = launch();
        startMatch(r, null);
        GameplayController c = controller(r);
        AtomicLong clock = new AtomicLong(7_000_000);
        FxSupport.fx(() -> c.useTurnTimerClock(clock::get));
        FxSupport.fx(c::tickTurnTimer);
        PlayerEntry first = state(r).getActivePlayer();
        advance(c, clock, 31_000);
        assertTrue(!first.equals(state(r).getActivePlayer()), "timeout passed the turn");
        FxSupport.fx(c::tickTurnTimer);
        assertTrue(c.getTurnTimerRemainingMillis() >= 29_000,
                "the next player starts again from 30 seconds");
    }

    @Test
    void saveAndResumeKeepTheLimitAndTheRemainingTime() throws Exception {
        Running first = launch();
        startMatch(first, "60 seconds");
        GameplayController c = controller(first);
        AtomicLong clock = new AtomicLong(5_000_000);
        FxSupport.fx(() -> c.useTurnTimerClock(clock::get));
        FxSupport.fx(c::tickTurnTimer);               // baseline
        advance(c, clock, 20_000);
        assertEquals(40_000, c.getTurnTimerRemainingMillis());

        FxSupport.waitUntil("save enabled", () -> {
            try {
                return FxSupport.fx(() -> !FxSupport.button(
                        first.scene.getRoot(), "Save Game").isDisable());
            } catch (Exception e) {
                return false;
            }
        }, 8000);
        FxSupport.click(first.scene.getRoot(), "Save Game");
        String saved = Files.readString(
                data().resolve("saved-game.properties"));
        assertTrue(saved.contains("timer.seconds=60"), saved);
        FxSupport.fx(() -> first.stage.close());

        // A new application instance, as after closing and reopening.
        Running second = launch();
        FxSupport.click(second.scene.getRoot(), "Continue Game");
        FxSupport.settle(second.scene);

        assertEquals(60, state(second).getTurnTimerSeconds());
        assertTrue(hasPanel(second));
        long left = controller(second).getTurnTimerRemainingMillis();
        assertTrue(left <= 40_000 && left >= 36_000,
                "continues from the saved 40 s (a little real time may "
                        + "pass before this check): " + left);
    }

    @Test
    void aRealQuestionPausesTheCountdownInChallengeMode() throws Exception {
        saveDefaultTimer(TurnTimerOption.SECONDS_30);
        Running r = launch();
        FxSupport.click(r.scene.getRoot(), "Challenge Mode");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> ((Button) r.scene.getRoot()
                .lookup("#start-quiz-master")).fire());
        FxSupport.settle(r.scene);
        assertTrue(hasPanel(r), "challenges use the Settings default");

        GameState state = state(r);
        GameplayController c = controller(r);
        AtomicLong clock = new AtomicLong(9_000_000);
        FxSupport.fx(() -> c.useTurnTimerClock(clock::get));
        FxSupport.fx(c::tickTurnTimer);
        PlayerEntry me = state.getActivePlayer();
        advance(c, clock, 4_000);
        assertEquals(26_000, c.getTurnTimerRemainingMillis());

        Piece piece = state.getPieces(me).get(0);
        List<Question> bank = new QuestionRepository(
                QuestionDatabaseInitializer.initializeForApplication(
                        data().resolve("questions.db"),
                        data().resolve("questions.properties")))
                .getAllQuestions();
        Method ask = GameplayController.class.getDeclaredMethod(
                "resolveQuestion", Piece.class, PlayerEntry.class,
                QuestionDifficulty.class);
        ask.setAccessible(true);
        Platform.runLater(() -> {
            try {
                ask.invoke(c, piece, me, QuestionDifficulty.MEDIUM);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        FxSupport.waitUntil("question dialog", () ->
                ChallengeLearningIntegrationUiTest
                        .questionDialog(r.stage) != null, 15_000);

        advance(c, clock, 120_000);                  // two minutes of thinking
        assertEquals(26_000, c.getTurnTimerRemainingMillis(),
                "the question used none of the turn time");
        assertEquals(me, state.getActivePlayer(), "nobody was skipped");

        ChallengeLearningIntegrationUiTest.answer(r.stage, bank, true);
        assertEquals("1 / 3", FxSupport.fx(() -> ((Label) r.scene.getRoot()
                .lookup("#challenge-progress-count-0")).getText()),
                "the challenge still counts the answer");
        advance(c, clock, 2_000);
        long left = c.getTurnTimerRemainingMillis();
        assertTrue(left < 26_000 && left >= 23_000,
                "counting resumed from where it stopped: " + left);
    }

    @Test
    void theTrainingAcademyAndLearningLabNeverShowTheTimer() throws Exception {
        saveDefaultTimer(TurnTimerOption.SECONDS_30);
        Running r = launch();
        FxSupport.fx(() -> ((Button) r.scene.getRoot()
                .lookup("#how-to-play-button")).fire());
        FxSupport.settle(r.scene);
        assertFalse(hasPanel(r), "Training Academy");
        FxSupport.fx(() -> r.app.hashCode());

        Running second = launch();
        FxSupport.fx(() -> ((Button) second.scene.getRoot()
                .lookup("#learning-lab-button")).fire());
        FxSupport.settle(second.scene);
        assertFalse(hasPanel(second), "Learning Lab");
        assertNull(FxSupport.fx(() -> second.scene.getRoot()
                .lookup("#turn-timer-choice")));
    }

    @Test
    void theSettingsScreenSavesTheDefaultTimerForTheNextStart()
            throws Exception {
        Running r = launch();
        FxSupport.fx(() -> ((javafx.scene.control.Button) r.scene.getRoot()
                .lookup("#settings-button")).fire());
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> ((ToggleButton) r.scene.getRoot()
                .lookup("#turn-timer-90")).fire());

        assertTrue(Files.readString(data().resolve("settings.properties"))
                .contains("turn.timer=SECONDS_90"));
        FxSupport.fx(() -> r.stage.close());

        // After a restart the choice is still selected, and Player Setup
        // starts on it.
        Running again = launch();
        FxSupport.fx(() -> ((javafx.scene.control.Button) again.scene.getRoot()
                .lookup("#settings-button")).fire());
        FxSupport.settle(again.scene);
        assertTrue(FxSupport.fx(() -> ((ToggleButton) again.scene.getRoot()
                .lookup("#turn-timer-90")).isSelected()));
        FxSupport.click(again.scene.getRoot(), "Back to Main Menu");
        FxSupport.click(again.scene.getRoot(), "New Game");
        FxSupport.settle(again.scene);
        assertEquals("90 seconds", FxSupport.fx(() -> timerChoice(again).getValue()));
    }
}
