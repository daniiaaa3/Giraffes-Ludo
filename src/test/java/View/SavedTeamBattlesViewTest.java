package View;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameDifficulty;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.TeamBattleSave;
import Model.TeamBattleSaveRepository.LoadResult;
import Model.TeamBattleSaveRepository.Status;
import Model.TeamBattleRules;
import Model.TeamBattleCheckpoint;
import Model.GameSnapshot;
import Model.Piece;
import java.util.EnumMap;
import Model.TurnTimerOption;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class SavedTeamBattlesViewTest {
    private Scene scene;
    private SavedTeamBattlesView view;
    private final List<UUID> resumed = new ArrayList<>();
    private final List<UUID> deleted = new ArrayList<>();
    private int backCount;
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }
    @AfterEach void close() throws Exception { FxSupport.closeAllWindows(); }

    private void open(List<LoadResult> entries, String error) throws Exception {
        FxSupport.fx(() -> {
            view = new SavedTeamBattlesView(entries, error, () -> backCount++,
                    resumed::add, deleted::add);
            scene = new Scene(view.getRoot(), 850, 600);
            var css = getClass().getResource("/styles/theme.css");
            if (css != null) scene.getStylesheets().add(css.toExternalForm());
            ReducedMotion.setEnabled(scene, true);
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();
        });
        FxSupport.settle(scene);
    }

    private LoadResult entry(String first, GameDifficulty difficulty, boolean assisting) {
        PlayerEntry actor = new PlayerEntry(first, PlayerColor.RED);
        PlayerEntry partner = new PlayerEntry("Nay", PlayerColor.YELLOW);
        PlayerEntry rival = new PlayerEntry("Dania", PlayerColor.BLUE);
        PlayerEntry rivalPartner = new PlayerEntry("Marwa", PlayerColor.GREEN);
        TeamBattleRules teams = new TeamBattleRules(first + " Giraffes", List.of(actor, partner),
                "Royal Lions", List.of(rival, rivalPartner));
        GameState game = GameState.forTeamBattle(teams, new Random(42) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
        game.setTurnTimer(TurnTimerOption.SECONDS_60, 22000);
        TeamBattleCheckpoint c = game.createTeamBattleCheckpoint();
        GameSnapshot s = c.board();
        if (assisting) {
            var positions = new EnumMap<PlayerColor, List<GameSnapshot.PiecePosition>>(s.pieces());
            var home = new GameSnapshot.PiecePosition(Piece.State.FINISHED, game.getFinishSteps(actor.color()));
            positions.put(actor.color(), List.of(home, home, home, home));
            c = new TeamBattleCheckpoint(c.teamAName(), c.teamBName(),
                    new GameSnapshot(s.difficulty(), s.players(), 0, s.finishedPlayers(),
                            s.skippedPlayers(), s.consecutiveSixes(), s.bonusRollPending(), s.ranking(),
                            s.elapsedMillis(), positions, s.safeSquares(), s.surpriseSquares(),
                            s.questionSquares(), s.turnTimerSeconds(), s.turnTimerRemainingMillis()), c.completedTurns());
        }
        TeamBattleSave save = new TeamBattleSave(UUID.randomUUID(), c,
                TIME.plusSeconds(difficulty.ordinal() * 60L));
        return new LoadResult(save.id(), Status.VALID, save, "");
    }

    private LoadResult corrupt() {
        return new LoadResult(UUID.randomUUID(), Status.CORRUPT, null, "Damaged save");
    }

    private Node node(String id) {
        return FxSupport.find(scene.getRoot(), n -> id.equals(n.getId())).stream().findFirst()
                .orElseThrow(() -> new AssertionError("Missing node " + id));
    }

    private boolean has(String id) {
        return !FxSupport.find(scene.getRoot(), n -> id.equals(n.getId())).isEmpty();
    }

    private String count() { return ((Label) node("saved-team-battles-count")).getText(); }
    private void fire(String id) { ((Button) node(id)).fire(); }
    private TextField search() { return (TextField) node("saved-team-battles-search"); }
    @SuppressWarnings("unchecked")
    private ComboBox<String> filter() { return (ComboBox<String>) node("saved-team-battles-difficulty"); }

    @Test void emptyStateAndBackNavigation() throws Exception {
        open(List.of(), null);
        FxSupport.fx(() -> {
            assertEquals("0 of 0 saved team battles", count());
            assertTrue(has("saved-team-battles-empty"));
            fire("saved-team-battles-back");
            assertEquals(1, backCount);
        });
    }

    @Test void showsBothTeamsProgressAndAssistantTurn() throws Exception {
        LoadResult assisting = entry("Yara", GameDifficulty.EASY, true);
        LoadResult normal = entry("Dania2", GameDifficulty.MEDIUM, false);
        open(List.of(assisting, normal), null);
        FxSupport.fx(() -> {
            assertEquals("2 of 2 saved team battles", count());
            assertEquals("Yara Giraffes  vs  Royal Lions",
                    ((Label) node("saved-match-" + assisting.id())).getText());
            assertEquals("Yara is assisting Nay",
                    ((Label) node("saved-team-turn-" + assisting.id())).getText());
            assertEquals(0.5, ((ProgressBar) node("saved-team-progress-A-" + assisting.id())).getProgress(), .00001);
            assertEquals(0.0, ((ProgressBar) node("saved-team-progress-B-" + assisting.id())).getProgress(), .00001);
            assertTrue(has("resume-team-battle-" + assisting.id()));
            assertTrue(has("resume-team-battle-" + normal.id()));
        });
    }

    @Test void searchDifficultyAndClearWorkTogether() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        LoadResult b = entry("Leen", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            search().setText("  yArA Giraffes ");
            assertEquals("1 of 2 saved team battles", count());
            assertTrue(has("saved-team-battle-" + a.id()));
            filter().setValue("Hard");
            assertEquals("0 of 2 saved team battles", count());
            assertTrue(has("saved-team-battles-empty"));
            fire("saved-team-battles-clear");
            assertEquals("2 of 2 saved team battles", count());
            assertEquals("All difficulties", filter().getValue());
        });
    }

    @Test void continuePassesExactSlotId() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, true);
        LoadResult b = entry("Leen", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            fire("resume-team-battle-" + b.id());
            assertEquals(List.of(b.id()), resumed);
            assertTrue(deleted.isEmpty());
        });
    }

    @Test void requiresConfirmationAndSupportsCancel() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        open(List.of(a), null);
        FxSupport.fx(() -> {
            fire("delete-team-battle-" + a.id());
            assertTrue(deleted.isEmpty());
            assertTrue(FxSupport.shown(node("confirm-delete-team-battle-" + a.id())));
            fire("cancel-delete-team-battle-" + a.id());
            assertFalse(FxSupport.shown(node("confirm-delete-team-battle-" + a.id())));
            assertTrue(deleted.isEmpty());
            fire("delete-team-battle-" + a.id());
            fire("confirm-delete-team-battle-" + a.id());
            assertEquals(List.of(a.id()), deleted);
        });
    }

    @Test void corruptAndUnsupportedSlotsCannotResumeButCanBeRemoved() throws Exception {
        LoadResult a = corrupt();
        LoadResult b = new LoadResult(UUID.randomUUID(), Status.INCOMPATIBLE, null, "Unsupported format");
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            assertEquals("2 of 2 saved team battles", count());
            assertFalse(has("resume-team-battle-" + a.id()));
            assertFalse(has("resume-team-battle-" + b.id()));
            fire("delete-team-battle-" + a.id());
            fire("confirm-delete-team-battle-" + a.id());
            assertEquals(List.of(a.id()), deleted);
        });
    }

    @Test void refreshRetainsSearchAndErrorDoesNotDiscardEntries() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        LoadResult b = entry("Leen", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            search().setText("Yara");
            view.showError("Could not delete the save");
            assertTrue(node("saved-team-battles-warning").isVisible());
            assertEquals("1 of 2 saved team battles", count());
            view.setEntries(List.of(a), null);
            assertEquals("Yara", search().getText());
            assertEquals("1 of 1 saved team battles", count());
            assertFalse(node("saved-team-battles-warning").isVisible());
        });
    }

    @Test void reducedMotionKeepsCardsVisibleAndPlayerSymbolsFollowSettings() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        open(List.of(a), null);
        FxSupport.fx(() -> {
            Node card = node("saved-team-battle-" + a.id());
            assertEquals(1.0, card.getOpacity(), .0001);
            assertEquals(0.0, card.getTranslateY(), .0001);
            PlayerSymbols.setEnabled(scene, true);
            assertEquals(4, FxSupport.find(card,
                    n -> n.getStyleClass().contains("player-symbol") && n.isVisible()).size());
            assertNotNull(((Button) node("resume-team-battle-" + a.id())).getAccessibleText());
        });
    }
    @Test void sortsValidEntriesAndKeepsDamagedSlotLast() throws Exception {
        LoadResult older = entry("Yara", GameDifficulty.EASY, false);
        LoadResult newer = entry("Leen", GameDifficulty.HARD, false);
        LoadResult damaged = corrupt();
        open(List.of(older, damaged, newer), null);
        FxSupport.fx(() -> {
            VBox list = (VBox) node("saved-team-battles-list");
            assertEquals("saved-team-battle-" + newer.id(), list.getChildren().get(0).getId());
            @SuppressWarnings("unchecked")
            ComboBox<String> order = (ComboBox<String>) node("saved-team-battles-order");
            order.setValue("Oldest first");
            assertEquals("saved-team-battle-" + older.id(), list.getChildren().get(0).getId());
            assertEquals("saved-team-battle-" + damaged.id(), list.getChildren().get(2).getId());
            fire("saved-team-battles-clear");
            assertEquals("Newest first", order.getValue());
        });
    }
}
