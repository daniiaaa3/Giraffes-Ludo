package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.TeamBattleHistoryRepository;
import Model.TeamBattleSaveRepository;
import Model.TeamBattleSaveRepository.LoadResult;
import Model.TurnRollRules.Outcome;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

/** Dedicated save/restore navigation through the real application and controller. */
class TeamBattleSaveFlowUiTest {
    private LudoApplication app;
    private Scene scene;
    private Path home;
    private String previousHome;

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }

    @BeforeEach void launch() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory("giraffes-team-save-home");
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


    @Test void savedScreenReturnsToSameLobby() throws Exception {
        openLobby();
        FxSupport.fx(() -> ((TextField) id("team-name-a")).setText("Golden Giraffes"));
        FxSupport.click(scene.getRoot(), "Saved Team Battles");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("saved-team-battles-screen", scene.getRoot().getId());
            assertNotNull(id("saved-team-battles-empty"));
        });
        FxSupport.click(scene.getRoot(), "Back");
        FxSupport.fx(() -> {
            assertEquals("team-battle-setup", scene.getRoot().getId());
            assertEquals("Golden Giraffes", ((TextField) id("team-name-a")).getText());
        });
    }

    @Test void savesAndResumesAssistantBoardFromFreshApplication() throws Exception {
        start();
        FxSupport.fx(() -> {
            GameState state = state();
            PlayerEntry actor = state.getActivePlayer();
            for (Piece piece : state.getPieces(actor)) place(state, piece, state.getFinishSteps(actor.color()));
            assertTrue(state.isAssisting(actor));
            assertTrue(gameplay().getSaveGameButton().isVisible());
            assertFalse(gameplay().getSaveGameButton().isDisabled());
            gameplay().getSaveGameButton().fire();
        });
        LoadResult original = onlySave();
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-game.properties")));
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-tournaments")));
        restartApplication();
        openSaved();
        FxSupport.click(scene.getRoot(), "Continue Team Battle");
        FxSupport.fx(() -> {
            GameState restored = state();
            assertEquals(original.save().checkpoint().board().pieces(),
                    restored.createTeamBattleCheckpoint().board().pieces());
            assertTrue(restored.isAssisting(restored.getActivePlayer()));
            assertEquals(original.save().checkpoint().board().players(), restored.getPlayers());
            assertNotNull(FxSupport.button(scene.getRoot(), "Save Team Battle"));
            gameplay().getSaveGameButton().fire();
        });
        assertEquals(original.id(), onlySave().id(), "resaving must update the same slot");
    }

    @Test void pendingMoveCannotOverwriteStableSave() throws Exception {
        start();
        FxSupport.click(scene.getRoot(), "Save Team Battle");
        LoadResult first = onlySave();
        FxSupport.fx(() -> {
            GameState game = state();
            assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(game.getActivePlayer(), 6));
            // Even if a stale control event arrives, the controller rechecks the checkpoint.
            gameplay().getSaveGameButton().fire();
        });
        assertEquals(first.save(), onlySave().save());
    }

    @Test void confirmedDeletionRemovesOnlySelectedSave() throws Exception {
        start();
        FxSupport.click(scene.getRoot(), "Save Team Battle");
        UUID first = onlySave().id();
        restartApplication();
        start();
        FxSupport.click(scene.getRoot(), "Save Team Battle");
        assertEquals(2, saves().loadAll().size());
        UUID second = saves().loadAll().stream().map(LoadResult::id).filter(id -> !id.equals(first)).findFirst().orElseThrow();
        restartApplication();
        openSaved();
        FxSupport.fx(() -> {
            ((Button) id("delete-team-battle-" + first)).fire();
            ((Button) id("cancel-delete-team-battle-" + first)).fire();
        });
        assertEquals(2, saves().loadAll().size());
        FxSupport.fx(() -> {
            ((Button) id("delete-team-battle-" + first)).fire();
            ((Button) id("confirm-delete-team-battle-" + first)).fire();
        });
        assertEquals(TeamBattleSaveRepository.Status.NONE, saves().load(first).status());
        assertEquals(second, onlySave().id());
    }

    @Test void completedMatchArchivesWithOriginalIdAndRemovesCheckpoint() throws Exception {
        start();
        FxSupport.click(scene.getRoot(), "Save Team Battle");
        LoadResult original = onlySave();
        FxSupport.fx(() -> {
            GameState game = state();
            PlayerEntry actor = game.getActivePlayer();
            PlayerEntry partner = game.getTeamBattleRules().orElseThrow().partnerOf(actor);
            for (Piece piece : game.getPieces(partner)) place(game, piece, game.getFinishSteps(partner.color()));
            List<Piece> own = game.getPieces(actor);
            int finish = game.getFinishSteps(actor.color());
            for (int i = 0; i < 3; i++) place(game, own.get(i), finish);
            place(game, own.get(3), finish - 1);
            assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(actor, 1));
            game.movePiece(actor, own.get(3));
            assertTrue(game.isGameOver());
            reportGameOver();
        });
        assertEquals(TeamBattleSaveRepository.Status.NONE, saves().load(original.id()).status());
        assertEquals(List.of(original.id()), archive().loadAll().records().stream().map(r -> r.id()).toList());
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/game-history.csv")));
        // Simulate a leftover checkpoint after a cleanup failure; it must not replay.
        saves().save(original.save());
        restartApplication();
        openSaved();
        FxSupport.click(scene.getRoot(), "Continue Team Battle");
        assertEquals(TeamBattleSaveRepository.Status.NONE, saves().load(original.id()).status());
        assertEquals(1, archive().loadAll().records().size());
        FxSupport.fx(() -> assertEquals("saved-team-battles-screen", scene.getRoot().getId()));
    }

    private void openLobby() throws Exception {
        FxSupport.click(scene.getRoot(), "Team Battle");
        FxSupport.settle(scene);
    }

    private void openSaved() throws Exception {
        openLobby();
        FxSupport.click(scene.getRoot(), "Saved Team Battles");
        FxSupport.settle(scene);
    }

    @SuppressWarnings("unchecked")
    private void start() throws Exception {
        openLobby();
        FxSupport.fx(() -> {
            ((TextField) id("team-name-a")).setText("Golden Giraffes");
            ((TextField) id("team-name-b")).setText("Royal Lions");
            String[] names = {"Yara", "Dania", "Nay", "Marwa"};
            for (int i = 0; i < names.length; i++) {
                ((TextField) id("team-player-" + (i + 1) + "-name")).setText(names[i]);
            }
            var difficulty = (ComboBox<String>) FxSupport.find(scene.getRoot(),
                    n -> n instanceof ComboBox<?> && "Game difficulty".equals(n.getAccessibleText())).get(0);
            difficulty.setValue("Easy");
            ((ComboBox<String>) id("turn-timer-choice")).setValue("Off");
        });
        FxSupport.click(scene.getRoot(), "Start Team Battle");
        FxSupport.settle(scene);
        FxSupport.fx(() -> assertNotNull(state()));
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

    private TeamBattleSaveRepository saves() {
        return new TeamBattleSaveRepository(home.resolve(".giraffes-ludo/saved-team-battles"));
    }

    private TeamBattleHistoryRepository archive() {
        return new TeamBattleHistoryRepository(home.resolve(".giraffes-ludo/team-battle-history"));
    }

    private LoadResult onlySave() throws Exception {
        var all = saves().loadAll();
        assertEquals(1, all.size());
        assertEquals(TeamBattleSaveRepository.Status.VALID, all.get(0).status());
        return all.get(0);
    }

    private Node id(String name) {
        return FxSupport.find(scene.getRoot(), n -> name.equals(n.getId())).stream()
                .findFirst().orElseThrow(() -> new AssertionError("Missing node: " + name));
    }

    private GameState state() { return (GameState) field("activeGameState"); }
    private GameplayView gameplay() { return (GameplayView) field("activeGameplayView"); }
    private Object field(String name) {
        try {
            Field field = LudoApplication.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(app);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }

    /** Script a legitimate near-finish board without waiting for random rolls. */
    private static void place(GameState state, Piece piece, int progress) {
        try {
            Method method = GameState.class.getDeclaredMethod("placeAt", Piece.class, int.class);
            method.setAccessible(true);
            method.invoke(state, piece, progress);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }

    private void reportGameOver() {
        try {
            Object controller = field("activeController");
            Method method = controller.getClass().getDeclaredMethod("reportGameOver");
            method.setAccessible(true);
            method.invoke(controller);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
}
