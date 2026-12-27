package View;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import Model.GameDifficulty;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.TeamBattleRules;
import Model.TeamBattleHistoryRepository;
import Model.TurnRollRules.Outcome;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class TeamBattleGameplayUiTest {
    private LudoApplication app;
    private Scene scene;
    private Path home;
    private String previousHome;

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }

    @BeforeEach void launch() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory("giraffes-team-home");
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
                // JavaFX's Windows DLLs may be locked until process exit.
                Path nativeCache = home.resolve(".openjfx");
                try (var children = Files.list(home)) {
                    for (Path child : children.toList()) {
                        if (child.equals(nativeCache)) continue;
                        try (var paths = Files.walk(child)) {
                            for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList())
                                Files.deleteIfExists(path);
                        }
                    }
                }
                if (!Files.exists(nativeCache)) Files.deleteIfExists(home);
            }
        }
    }

    @Test void mainMenuOpensTeamLobbyAndBackPreservesNormalSetup() throws Exception {
        FxSupport.click(scene.getRoot(), "Team Battle");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("team-battle-setup", scene.getRoot().getId());
            assertNotNull(id("team-player-4-name"));
        });
        FxSupport.click(scene.getRoot(), "Back to Menu");
        FxSupport.click(scene.getRoot(), "New Game");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertNotNull(FxSupport.button(scene.getRoot(), "Start Game"));
            assertNull(scene.getRoot().lookup("#team-name-a"));
        });
    }

    @Test void selectedDifficultyStartsRealTeamBoardWithDedicatedSave() throws Exception {
        openAndStart("Hard");
        assertTrue(archive().loadAll().records().isEmpty());
        FxSupport.fx(() -> {
            GameState state = state();
            assertEquals(GameDifficulty.HARD, state.getDifficulty());
            assertEquals(4, state.getPlayers().size());
            assertEquals(0, state.getTurnTimerSeconds());
            assertEquals(List.of("Yara", "Nay"), state.getTeamBattleRules().orElseThrow()
                    .getTeam(TeamBattleRules.TeamId.A).members().stream().map(PlayerEntry::name).toList());
            assertEquals("0 / 8", ((Label) id("team-progress-a")).getText());
            assertEquals("0 / 8", ((Label) id("team-progress-b")).getText());
            assertTrue(gameplay().getSaveGameButton().isVisible());
            assertTrue(gameplay().getSaveGameButton().isManaged());
            assertFalse(gameplay().getSaveGameButton().isDisabled());
            assertEquals("Save Team Battle", gameplay().getSaveGameButton().getText());
            assertNotNull(FxSupport.button(scene.getRoot(), "Roll Dice"));
            assertFalse(state.isSaveCheckpoint(), "ordinary save format must remain unavailable");
            assertTrue(state.isTeamBattleSaveCheckpoint());
            gameplay().getSaveGameButton().fire();
        });
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-game.properties")));
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-tournaments")));
        var saved = new Model.TeamBattleSaveRepository(
                home.resolve(".giraffes-ludo/saved-team-battles")).loadAll();
        assertEquals(1, saved.size());
        assertEquals(Model.TeamBattleSaveRepository.Status.VALID, saved.get(0).status());
        assertEquals(GameDifficulty.HARD, saved.get(0).save().difficulty());
        assertTrue(archive().loadAll().records().isEmpty(), "an unfinished team match is not history");
    }

    @Test void assistantStatusAndSelectablePiecesUsePartnersColor() throws Exception {
        openAndStart("Easy");
        FxSupport.fx(() -> {
            GameState state = state();
            PlayerEntry actor = finishOwnAndRotate(state);
            PlayerEntry partner = state.getControlledPlayer(actor).orElseThrow();
            assertTrue(state.isAssisting(actor));
            assertEquals(Outcome.MOVE_REQUIRED, state.recordRoll(actor, 6));
            refresh();
            assertEquals(actor.name() + " assists " + partner.name(),
                    ((Label) id("team-assist-status")).getText());
            String suffix = state.getTeamBattleRules().orElseThrow().teamOf(actor)
                    .id().name().toLowerCase(java.util.Locale.ROOT);
            assertEquals("4 / 8", ((Label) id("team-progress-" + suffix)).getText());
            assertEquals(state.getPieces(partner), state.getSelectablePieces());
            assertTrue(FxSupport.find(scene.getRoot(), n -> n instanceof Label l
                    && "▶  Assisting".equals(l.getText()) && l.isVisible()).size() == 1);
        });
    }

    @Test void finalAssistedMoveShowsBothChampionsAndRematchIsFresh() throws Exception {
        openAndStart("Easy");
        GameState original = FxSupport.fx(this::state);
        String winningName = FxSupport.fx(() -> {
            PlayerEntry actor = finishOwnAndRotate(original);
            PlayerEntry partner = original.getControlledPlayer(actor).orElseThrow();
            Piece last = nearFinish(original, partner);
            assertEquals(Outcome.MOVE_REQUIRED, original.recordRoll(actor, 1));
            refresh();
            // Execute the real controller's selection and animation completion,
            // with a scripted near-home board rather than a whole random match.
            invoke(controller(), "handlePieceSelection", new Class<?>[]{Piece.class}, last);
            return original.getTeamBattleRules().orElseThrow().teamOf(actor).name();
        });
        FxSupport.waitUntil("team results", () -> "team-battle-results".equals(
                scene.getRoot().getId()), 8000);
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals(winningName + " wins!", ((Label) id("team-battle-winner")).getText());
            Node champions = id("team-champions-card");
            for (PlayerEntry winner : original.getWinningTeam().orElseThrow().members())
                assertFalse(FxSupport.find(champions, n -> n instanceof Label l
                        && winner.name().equals(l.getText())).isEmpty());
        });
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/game-history.csv")));
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/saved-game.properties")));
        var records = archive().loadAll().records();
        assertEquals(1, records.size());
        assertEquals(original.getWinningTeam().orElseThrow().id(), records.get(0).winner());
        assertEquals(winningName, records.get(0).winningTeam().name());
        assertEquals(8, records.get(0).winningTeam().finishedPieces());
        assertEquals(0, records.get(0).losingTeam().finishedPieces());
        FxSupport.fx(() -> {
            assertEquals("Team Battle saved to history", ((Label) id("team-archive-status")).getText());
            assertFalse(id("team-results-retry-save").isVisible());
        });
        // Live results can open the archive and return to the same result screen.
        FxSupport.click(scene.getRoot(), "Team Battle History");
        FxSupport.settle(scene);
        FxSupport.fx(() -> assertEquals("team-battle-history-screen", scene.getRoot().getId()));
        FxSupport.click(scene.getRoot(), "View Results");
        FxSupport.settle(scene);
        FxSupport.fx(() -> assertEquals("team-battle-archived-results", scene.getRoot().getId()));
        FxSupport.click(scene.getRoot(), "Back to Team Battle History");
        FxSupport.click(scene.getRoot(), "Back");
        FxSupport.fx(() -> assertEquals("team-battle-results", scene.getRoot().getId()));
        FxSupport.click(scene.getRoot(), "Play Again");
        FxSupport.fx(() -> {
            assertNotSame(original, state());
            assertEquals(original.getPlayers(), state().getPlayers());
            assertEquals(original.getDifficulty(), state().getDifficulty());
            assertTrue(state().getWinningTeam().isEmpty());
            assertEquals("0 / 8", ((Label) id("team-progress-a")).getText());
            assertEquals("0 / 8", ((Label) id("team-progress-b")).getText());
        });
        assertEquals(records, archive().loadAll().records(), "unfinished rematch must not be saved");
    }

    @Test void failedArchiveSaveCanBeRetriedFromResultScreen() throws Exception {
        Path folder = home.resolve(".giraffes-ludo/team-battle-history");
        Files.createDirectories(folder.getParent());
        Files.writeString(folder, "blocked");
        openAndStart("Easy");
        FxSupport.fx(() -> {
            GameState game = state();
            PlayerEntry actor = finishOwnAndRotate(game);
            PlayerEntry partner = game.getControlledPlayer(actor).orElseThrow();
            Piece last = nearFinish(game, partner);
            assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(actor, 1));
            refresh();
            invoke(controller(), "handlePieceSelection", new Class<?>[]{Piece.class}, last);
        });
        FxSupport.waitUntil("team results", () -> "team-battle-results".equals(
                scene.getRoot().getId()), 8000);
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertTrue(id("team-results-retry-save").isVisible());
            assertEquals("Could not finish saving this match. Retry before leaving.",
                    ((Label) id("team-archive-status")).getText());
        });
        Files.delete(folder);
        FxSupport.click(scene.getRoot(), "Retry Save");
        FxSupport.fx(() -> {
            assertFalse(id("team-results-retry-save").isVisible());
            assertEquals("Team Battle saved to history", ((Label) id("team-archive-status")).getText());
        });
        assertEquals(1, archive().loadAll().records().size());
    }

    private TeamBattleHistoryRepository archive() {
        return new TeamBattleHistoryRepository(home.resolve(".giraffes-ludo/team-battle-history"));
    }

    @Test void ordinaryGameplayDoesNotShowTeamPanelOrHideSave() throws Exception {
        FxSupport.fx(() -> {
            var players = List.of(
                    new PlayerEntry("One", Model.GameSetup.PlayerColor.RED),
                    new PlayerEntry("Two", Model.GameSetup.PlayerColor.BLUE));
            GameState normal = GameState.forDifficulty(players, new Random(1), GameDifficulty.EASY);
            GameplayView view = new GameplayView(normal);
            view.updateBoard(normal);
            assertTrue(FxSupport.find(view.getRoot(), n -> "team-battle-panel".equals(n.getId())).isEmpty());
            assertTrue(view.getSaveGameButton().isVisible());
            assertTrue(normal.getTeamBattleRules().isEmpty());
        });
    }

    @SuppressWarnings("unchecked")
    private void openAndStart(String difficulty) throws Exception {
        FxSupport.click(scene.getRoot(), "Team Battle");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            String[] names = {"Yara", "Dania", "Nay", "Marwa"};
            for (int i = 0; i < names.length; i++)
                ((TextField) id("team-player-" + (i + 1) + "-name")).setText(names[i]);
            ((ComboBox<String>) id("team-difficulty-choice")).setValue(difficulty);
            ((ComboBox<String>) id("turn-timer-choice")).setValue("Off");
        });
        FxSupport.click(scene.getRoot(), "Start Team Battle");
        FxSupport.settle(scene);
    }

    private PlayerEntry finishOwnAndRotate(GameState state) {
        PlayerEntry actor = state.getActivePlayer();
        Piece last = nearFinish(state, actor);
        assertEquals(Outcome.MOVE_REQUIRED, state.recordRoll(actor, 1));
        assertEquals(Outcome.TURN_PASSED, state.movePiece(actor, last));
        assertFalse(state.isGameOver());
        for (int i = 0; i < 3; i++) state.forfeitTurn(state.getActivePlayer());
        assertEquals(actor, state.getActivePlayer());
        return actor;
    }

    private Piece nearFinish(GameState state, PlayerEntry player) {
        int finish = state.getFinishSteps(player.color());
        for (int i = 0; i < 3; i++)
            invoke(state, "placeAt", new Class<?>[]{Piece.class, int.class},
                    state.getPieces(player).get(i), finish);
        Piece last = state.getPieces(player).get(3);
        invoke(state, "placeAt", new Class<?>[]{Piece.class, int.class}, last, finish - 1);
        return last;
    }

    private Node id(String name) {
        return FxSupport.find(scene.getRoot(), n -> name.equals(n.getId())).stream()
                .findFirst().orElseThrow(() -> new AssertionError("Missing node: " + name));
    }

    private GameState state() { return (GameState) field("activeGameState"); }
    private GameplayView gameplay() { return (GameplayView) field("activeGameplayView"); }
    private Object controller() { return field("activeController"); }
    private void refresh() { invoke(controller(), "refreshView", new Class<?>[0]); }

    private Object field(String name) {
        try {
            Field f = LudoApplication.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(app);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static void invoke(Object target, String name, Class<?>[] types, Object... args) {
        try {
            Method method = target.getClass().getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(target, args);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
