package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.TournamentSession;
import Model.TurnTimerOption;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Real JavaFX navigation and setup; completed results are scripted for the
 * three-round flow so this test does not wait for random full matches. */
class TournamentFlowUiTest {
    private LudoApplication app;
    private Scene scene;
    private Path home;
    private String previousHome;

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }

    @BeforeEach void launch() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory("giraffes-tournament-home");
        System.setProperty("user.home", home.toString());
        FxSupport.fx(() -> {
            app = new LudoApplication();
            Stage stage = new Stage();
            app.start(stage);
            scene = stage.getScene();
        });
        FxSupport.settle(scene);
    }

    @AfterEach void close() throws Exception {
        try {
            if (app != null) FxSupport.fx(app::stop);
            FxSupport.closeAllWindows();
        } finally {
            System.setProperty("user.home", previousHome);
            if (home != null) {
                cleanTestHome(home);
            }
        }
    }

    /**
     * Delete test application data, but do not touch the JavaFX native cache.
     * On Windows a loaded native DLL can remain locked until the JVM exits.
     * If JavaFX used this temporary home for its cache, keep only that cache
     * and its parent. Unexpected errors deleting test data still fail the test.
     */
    private static void cleanTestHome(Path testHome) throws java.io.IOException {
        Path nativeCache = testHome.resolve(".openjfx");
        List<Path> children;
        try (var stream = Files.list(testHome)) {
            children = stream.toList();
        }
        for (Path child : children) {
            if (child.equals(nativeCache)) continue;
            List<Path> paths;
            try (var walk = Files.walk(child)) {
                paths = walk.sorted(java.util.Comparator.reverseOrder()).toList();
            }
            for (Path path : paths) {
                Files.deleteIfExists(path);
            }
        }
        if (!Files.exists(nativeCache)) {
            Files.deleteIfExists(testHome);
        }
    }

    @Test void tournamentEntryAndRoundSelectionReuseTheOriginalLobby() throws Exception {
        FxSupport.click(scene.getRoot(), "Tournament Mode");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("tournament-setup", scene.getRoot().getId());
            ToggleButton three = (ToggleButton) scene.getRoot().lookup("#tournament-rounds-3");
            ToggleButton five = (ToggleButton) scene.getRoot().lookup("#tournament-rounds-5");
            assertTrue(three.isSelected());
            five.fire();
            assertTrue(five.isSelected());
            assertFalse(three.isSelected());
            Label summary = (Label) scene.getRoot().lookup("#tournament-format-summary");
            assertTrue(summary.getText().startsWith("5 matches"));
            five.fire();
            assertTrue(five.isSelected(), "one round format must always remain selected");
            assertNotNull(FxSupport.button(scene.getRoot(), "Start Tournament"));
        });
        FxSupport.click(scene.getRoot(), "Back to Menu");
        FxSupport.click(scene.getRoot(), "New Game");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertNull(scene.getRoot().lookup("#tournament-rounds-3"));
            assertNotNull(FxSupport.button(scene.getRoot(), "Start Game"));
        });
    }

    @Test void fiveRoundTournamentStartsWithSelectedDifficultyAndNoStandardSave() throws Exception {
        openAndFill(true);
        FxSupport.click(scene.getRoot(), "Start Tournament");
        FxSupport.fx(() -> {
            TournamentSession session = session();
            assertEquals(5, session.getTotalRounds());
            assertEquals(GameDifficulty.MEDIUM, session.getDifficulty());
            assertEquals(List.of("Yara", "Nay"), session.getPlayers().stream().map(PlayerEntry::name).toList());
            assertEquals(TournamentSession.Phase.PLAYING, session.getPhase());
            GameplayView gameplay = gameplay();
            assertNotNull(gameplay.getRoot().lookup("#tournament-round-indicator"));
            assertTrue(gameplay.getSaveGameButton().isVisible());
            assertEquals("Save Tournament", gameplay.getSaveGameButton().getText());
            assertNotNull(FxSupport.button(scene.getRoot(), "Roll Dice"));
        });
    }

    @Test void threeRoundFlowAccumulatesPointsAndShowsChampion() throws Exception {
        openAndFill(false);
        FxSupport.click(scene.getRoot(), "Start Tournament");
        TournamentSession session = FxSupport.fx(this::session);
        List<PlayerEntry> players = session.getPlayers();

        for (int round = 1; round <= 3; round++) {
            final int number = round;
            GameplayView oldView = FxSupport.fx(this::gameplay);
            List<PlayerEntry> ranking = round == 2
                    ? List.of(players.get(1), players.get(0)) : players;
            GameResult result = new GameResult(ranking, session.getDifficulty(),
                    Duration.ofMinutes(2), Instant.EPOCH.plusSeconds(round));
            FxSupport.fx(() -> finish(oldView, session, number, result));
            FxSupport.settle(scene);
            assertEquals(round, session.getCompletedRounds());
            if (round < 3) {
                assertEquals("tournament-standings", FxSupport.fx(() -> scene.getRoot().getId()));
                FxSupport.click(scene.getRoot(), "Play Next Round");
                FxSupport.fx(() -> {
                    assertNotSame(oldView, gameplay(), "each round gets a fresh board");
                    assertEquals(players, ((GameState) field("activeGameState")).getPlayers());
                });
            }
        }
        FxSupport.fx(() -> {
            assertEquals("tournament-final", scene.getRoot().getId());
            assertEquals("Yara", ((Label) scene.getRoot().lookup("#tournament-champion")).getText());
            assertEquals(13, session.getStandings().get(0).points());
            assertFalse(((javafx.scene.control.Button) scene.getRoot()
                    .lookup("#tournament-next-round")).isVisible());
        });
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/game-history.csv")),
                "tournament rounds must not enter ordinary match history");
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-game.properties")));
        assertEquals(Model.TournamentSaveRepository.Status.NONE, saves().load(session.getId()).status());
        var archive = new Model.TournamentHistoryRepository(home.resolve(".giraffes-ludo/tournament-history"));
        assertEquals(1, archive.loadAll().records().size());
        assertEquals(List.of(players.get(0)), archive.loadAll().records().get(0).champions());
        FxSupport.click(scene.getRoot(), "Tournament History");
        FxSupport.settle(scene);
        assertEquals("tournament-history-screen", FxSupport.fx(() -> scene.getRoot().getId()));
        FxSupport.click(scene.getRoot(), "View Results");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("Yara", ((Label) scene.getRoot().lookup("#tournament-champion")).getText());
            assertNotNull(scene.getRoot().lookup("#tournament-round-breakdown"));
        });
        FxSupport.click(scene.getRoot(), "Back to Tournament History");
        FxSupport.click(scene.getRoot(), "Back");
        FxSupport.click(scene.getRoot(), "Main Menu");
        assertNull(FxSupport.fx(this::session));
        assertEquals(1, archive.loadAll().records().size());
    }

    @Test void tournamentHistoryReturnsToSameFiltersAndScrollPosition() throws Exception {
        var archive = new Model.TournamentHistoryRepository(
                home.resolve(".giraffes-ludo/tournament-history"));
        var players = List.of(new PlayerEntry("Yara", PlayerColor.RED),
                new PlayerEntry("Nay", PlayerColor.BLUE));
        for (int i = 0; i < 8; i++) {
            var tournament = new TournamentSession(players, GameDifficulty.EASY, 3);
            for (int j = 0; j < 3; j++) {
                int round = tournament.startRound();
                tournament.recordRound(round, new GameResult(players, GameDifficulty.EASY,
                        Duration.ofMinutes(2), Instant.EPOCH.plusSeconds(i * 10L + j)));
            }
            archive.save(tournament);
        }

        FxSupport.click(scene.getRoot(), "Tournament Mode");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Tournament History");
        FxSupport.settle(scene);

        var archiveRoot = FxSupport.fx(() -> scene.getRoot());
        var scroll = FxSupport.fx(() -> (javafx.scene.control.ScrollPane)
                archiveRoot.lookup("#tournament-history-scroll"));
        FxSupport.fx(() -> {
            ((TextField) archiveRoot.lookup("#tournament-history-search")).setText("Nay");
            historyCombo(archiveRoot, "tournament-history-difficulty").setValue("Easy");
            historyCombo(archiveRoot, "tournament-history-order").setValue("Oldest first");
        });
        FxSupport.settle(scene);
        double savedPosition = FxSupport.fx(() -> {
            assertTrue(scroll.getContent().getBoundsInLocal().getHeight()
                    > scroll.getViewportBounds().getHeight(), "archive must actually scroll");
            scroll.setVvalue(0.65);
            return scroll.getVvalue();
        });

        FxSupport.click(archiveRoot, "View Results");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Back to Tournament History");
        FxSupport.settle(scene);

        FxSupport.fx(() -> {
            assertSame(archiveRoot, scene.getRoot());
            assertEquals("Nay", ((TextField) archiveRoot.lookup("#tournament-history-search")).getText());
            assertEquals("Easy", historyCombo(archiveRoot, "tournament-history-difficulty").getValue());
            assertEquals("Oldest first", historyCombo(archiveRoot, "tournament-history-order").getValue());
            assertEquals(savedPosition, scroll.getVvalue(), 0.001);
            assertEquals("8 of 8 completed tournaments",
                    ((Label) archiveRoot.lookup("#tournament-history-count")).getText());
        });
        assertEquals(8, archive.loadAll().records().size(), "viewing history must not create new records");
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<String> historyCombo(javafx.scene.Parent root, String id) {
        return (ComboBox<String>) root.lookup("#" + id);
    }

    @Test void activeRoundSaveUsesSeparateSlotAndResumesRealBoard() throws Exception {
        openAndFill(false);
        FxSupport.click(scene.getRoot(), "Start Tournament");
        TournamentSession original = FxSupport.fx(this::session);
        GameState state = FxSupport.fx(() -> (GameState) field("activeGameState"));
        FxSupport.click(scene.getRoot(), "Save Tournament");
        var loaded = saves().load(original.getId());
        assertEquals(Model.TournamentSaveRepository.Status.VALID, loaded.status());
        assertEquals(state.getActivePlayer(), loaded.save().restoreActiveRound().orElseThrow().getActivePlayer());
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-game.properties")));
        // Exercise a fresh application instance against the same persisted slot.
        restartApplication();
        FxSupport.click(scene.getRoot(), "Tournament Mode");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Saved Tournaments");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Continue Tournament");
        FxSupport.fx(() -> {
            assertEquals(original.getId(), session().getId());
            assertEquals(TournamentSession.Phase.PLAYING, session().getPhase());
            assertEquals(0, session().getCompletedRounds());
            assertEquals(loaded.save().activeRoundSnapshot().pieces(),
                    ((GameState) field("activeGameState")).createSnapshot().pieces());
            assertNotNull(FxSupport.button(scene.getRoot(), "Save Tournament"));
        });
    }

    @Test void betweenRoundsAutoSaveThenResumePreservesPointsAndRoundNumber() throws Exception {
        openAndFill(false);
        FxSupport.click(scene.getRoot(), "Start Tournament");
        TournamentSession original = FxSupport.fx(this::session);
        GameplayView oldView = FxSupport.fx(this::gameplay);
        GameResult result = new GameResult(original.getPlayers(), original.getDifficulty(),
                Duration.ofMinutes(2), Instant.EPOCH);
        FxSupport.fx(() -> finish(oldView, original, 1, result));
        assertEquals(Model.TournamentSaveRepository.Status.VALID, saves().load(original.getId()).status());
        FxSupport.click(scene.getRoot(), "Save & Exit");
        FxSupport.click(scene.getRoot(), "Tournament Mode");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Saved Tournaments");
        FxSupport.settle(scene);
        FxSupport.click(scene.getRoot(), "Continue Tournament");
        FxSupport.fx(() -> {
            assertEquals("tournament-standings", scene.getRoot().getId());
            assertEquals(original.getId(), session().getId());
            assertEquals(1, session().getCompletedRounds());
            assertEquals(original.getStandings(), session().getStandings());
        });
        FxSupport.click(scene.getRoot(), "Play Next Round");
        FxSupport.fx(() -> {
            assertEquals(TournamentSession.Phase.PLAYING, session().getPhase());
            assertEquals(1, session().getCompletedRounds());
            assertEquals("TOURNAMENT • 2 / 3", ((Label) gameplay().getRoot()
                    .lookup("#tournament-round-indicator")).getText());
        });
    }

    private Model.TournamentSaveRepository saves() {
        return new Model.TournamentSaveRepository(home.resolve(".giraffes-ludo/saved-tournaments"));
    }

    private void restartApplication() throws Exception {
        FxSupport.fx(app::stop);
        FxSupport.closeAllWindows();
        FxSupport.fx(() -> {
            app = new LudoApplication();
            Stage stage = new Stage();
            app.start(stage);
            scene = stage.getScene();
        });
        FxSupport.settle(scene);
    }

    @SuppressWarnings("unchecked")
    private void openAndFill(boolean fiveRounds) throws Exception {
        FxSupport.click(scene.getRoot(), "Tournament Mode");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            if (fiveRounds) ((ToggleButton) scene.getRoot().lookup("#tournament-rounds-5")).fire();
            ComboBox<String> difficulty = (ComboBox<String>) FxSupport.find(scene.getRoot(),
                    n -> n instanceof ComboBox<?> && "Game difficulty".equals(n.getAccessibleText())).get(0);
            difficulty.setValue(fiveRounds ? "Medium" : "Easy");
            ((ComboBox<String>) scene.getRoot().lookup("#turn-timer-choice")).setValue("Off");
            var fields = FxSupport.find(scene.getRoot(), n -> n instanceof TextField && FxSupport.shown(n));
            ((TextField) fields.get(0)).setText("Yara");
            ((TextField) fields.get(1)).setText("Nay");
            var tiles = FxSupport.find(scene.getRoot(),
                    n -> n instanceof ToggleButton t && t.getUserData() instanceof PlayerColor);
            ((ToggleButton) tiles.get(0)).setSelected(true);
            ((ToggleButton) tiles.get(5)).setSelected(true);
        });
    }

    private TournamentSession session() { return (TournamentSession) field("activeTournament"); }
    private GameplayView gameplay() { return (GameplayView) field("activeGameplayView"); }
    private Object field(String name) {
        try {
            Field field = LudoApplication.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(app);
        } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
    }

    private void finish(GameplayView view, TournamentSession session, int round, GameResult result) {
        try {
            Method method = LudoApplication.class.getDeclaredMethod("showTournamentRoundResult",
                    Scene.class, GameplayView.class, TournamentSession.class, int.class,
                    TurnTimerOption.class, GameResult.class);
            method.setAccessible(true);
            method.invoke(app, scene, view, session, round, TurnTimerOption.OFF, result);
        } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
    }
}

