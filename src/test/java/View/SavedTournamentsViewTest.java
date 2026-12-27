package View;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.TournamentSave;
import Model.TournamentSaveRepository.LoadResult;
import Model.TournamentSaveRepository.Status;
import Model.TournamentSession;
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

class SavedTournamentsViewTest {
    private Scene scene;
    private SavedTournamentsView view;
    private final List<UUID> resumed = new ArrayList<>();
    private final List<UUID> deleted = new ArrayList<>();
    private int backCount;
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }
    @AfterEach void close() throws Exception { FxSupport.closeAllWindows(); }

    private void open(List<LoadResult> entries, String error) throws Exception {
        FxSupport.fx(() -> {
            view = new SavedTournamentsView(entries, error, () -> backCount++,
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

    private LoadResult entry(String first, GameDifficulty difficulty, boolean active) {
        return entry(first, difficulty, active, TIME);
    }

    private LoadResult entry(String first, GameDifficulty difficulty, boolean active, Instant savedAt) {
        List<PlayerEntry> players = List.of(new PlayerEntry(first, PlayerColor.RED),
                new PlayerEntry("Nay", PlayerColor.BLUE));
        TournamentSession s = new TournamentSession(players, difficulty, 3);
        s.recordRound(s.startRound(), new GameResult(players, difficulty, Duration.ofMinutes(3), TIME));
        TournamentSave save;
        if (active) {
            s.startRound();
            GameState game = GameState.forDifficulty(players, new Random(42), difficulty);
            game.setTurnTimer(TurnTimerOption.SECONDS_60, 22000);
            save = TournamentSave.captureActive(s, TurnTimerOption.SECONDS_60, game, savedAt);
        } else {
            save = TournamentSave.captureBetweenRounds(s, TurnTimerOption.OFF, savedAt);
        }
        return new LoadResult(s.getId(), Status.VALID, save, "");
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

    private String count() { return ((Label) node("saved-tournaments-count")).getText(); }
    private void fire(String id) { ((Button) node(id)).fire(); }
    private TextField search() { return (TextField) node("saved-tournaments-search"); }
    @SuppressWarnings("unchecked")
    private ComboBox<String> filter() { return (ComboBox<String>) node("saved-tournaments-difficulty"); }

    @SuppressWarnings("unchecked")
    private ComboBox<String> order() { return (ComboBox<String>) node("saved-tournaments-order"); }

    private List<String> rowIds() {
        return ((VBox) node("saved-tournaments-list")).getChildren().stream()
                .map(Node::getId).toList();
    }

    @Test void emptyStateAndBackNavigation() throws Exception {
        open(List.of(), null);
        FxSupport.fx(() -> {
            assertEquals("0 of 0 saved tournaments", count());
            assertTrue(has("saved-tournaments-empty"));
            fire("saved-tournaments-back");
            assertEquals(1, backCount);
        });
    }

    @Test void showsProgressAndDistinctActiveAndUpcomingRoundLabels() throws Exception {
        LoadResult playing = entry("Yara", GameDifficulty.EASY, true);
        LoadResult between = entry("Dania", GameDifficulty.MEDIUM, false);
        open(List.of(playing, between), null);
        FxSupport.fx(() -> {
            assertEquals("2 of 2 saved tournaments", count());
            assertEquals("Round 2 of 3", ((Label) node("saved-round-" + playing.id())).getText());
            assertEquals("Next round 2 of 3", ((Label) node("saved-round-" + between.id())).getText());
            assertEquals(1.0/3, ((ProgressBar) node("saved-progress-" + playing.id())).getProgress(), .00001);
            assertTrue(has("resume-tournament-" + playing.id()));
            assertTrue(has("resume-tournament-" + between.id()));
        });
    }

    @Test void searchDifficultyAndClearWorkTogether() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        LoadResult b = entry("Marwa", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            search().setText("  yArA ");
            assertEquals("1 of 2 saved tournaments", count());
            assertTrue(has("saved-tournament-" + a.id()));
            order().setValue("Oldest first");
            filter().setValue("Hard");
            assertEquals("0 of 2 saved tournaments", count());
            assertTrue(has("saved-tournaments-empty"));
            fire("saved-tournaments-clear");
            assertEquals("2 of 2 saved tournaments", count());
            assertEquals("All difficulties", filter().getValue());
            assertEquals("Newest first", order().getValue());
            assertEquals("", search().getText());
        });
    }

    @Test void sortingUsesSavedDatesAndKeepsUnreadableSlotsLast() throws Exception {
        LoadResult older = entry("Yara", GameDifficulty.EASY, false, TIME.plusSeconds(60));
        LoadResult newer = entry("Marwa", GameDifficulty.HARD, false, TIME.plusSeconds(120));
        LoadResult damaged = corrupt();
        open(List.of(damaged, older, newer), null);
        FxSupport.fx(() -> {
            assertEquals(List.of("saved-tournament-" + newer.id(),
                    "saved-tournament-" + older.id()), rowIds().subList(0, 2));
            assertEquals(3, rowIds().size());
            order().setValue("Oldest first");
            assertEquals(List.of("saved-tournament-" + older.id(),
                    "saved-tournament-" + newer.id()), rowIds().subList(0, 2));
            assertEquals(3, rowIds().size());
            assertFalse(has("resume-tournament-" + damaged.id()));
            assertTrue(has("delete-tournament-" + damaged.id()));
        });
    }

    @Test void refreshingEntriesRetainsSelectedSortOrder() throws Exception {
        LoadResult older = entry("Yara", GameDifficulty.EASY, false, TIME.plusSeconds(60));
        LoadResult newer = entry("Marwa", GameDifficulty.EASY, false, TIME.plusSeconds(120));
        open(List.of(newer), null);
        FxSupport.fx(() -> {
            order().setValue("Oldest first");
            view.setEntries(List.of(newer, older), null);
            assertEquals("Oldest first", order().getValue());
            assertEquals(List.of("saved-tournament-" + older.id(),
                    "saved-tournament-" + newer.id()), rowIds());
        });
    }

    @Test void continuePassesExactSlotId() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, true);
        LoadResult b = entry("Marwa", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            fire("resume-tournament-" + b.id());
            assertEquals(List.of(b.id()), resumed);
            assertTrue(deleted.isEmpty());
        });
    }

    @Test void requiresConfirmationAndSupportsCancel() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        open(List.of(a), null);
        FxSupport.fx(() -> {
            fire("delete-tournament-" + a.id());
            assertTrue(deleted.isEmpty());
            assertTrue(FxSupport.shown(node("confirm-delete-tournament-" + a.id())));
            fire("cancel-delete-tournament-" + a.id());
            assertFalse(FxSupport.shown(node("confirm-delete-tournament-" + a.id())));
            assertTrue(deleted.isEmpty());
            fire("delete-tournament-" + a.id());
            fire("confirm-delete-tournament-" + a.id());
            assertEquals(List.of(a.id()), deleted);
        });
    }

    @Test void corruptAndUnsupportedSlotsCannotResumeButCanBeRemoved() throws Exception {
        LoadResult a = corrupt();
        LoadResult b = new LoadResult(UUID.randomUUID(), Status.INCOMPATIBLE, null, "Unsupported format");
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            assertEquals("2 of 2 saved tournaments", count());
            assertFalse(has("resume-tournament-" + a.id()));
            assertFalse(has("resume-tournament-" + b.id()));
            fire("delete-tournament-" + a.id());
            fire("confirm-delete-tournament-" + a.id());
            assertEquals(List.of(a.id()), deleted);
        });
    }

    @Test void refreshRetainsSearchAndErrorDoesNotDiscardEntries() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        LoadResult b = entry("Marwa", GameDifficulty.HARD, false);
        open(List.of(a,b), null);
        FxSupport.fx(() -> {
            search().setText("Yara");
            view.showError("Could not delete the save");
            assertTrue(node("saved-tournaments-warning").isVisible());
            assertEquals("1 of 2 saved tournaments", count());
            view.setEntries(List.of(a), null);
            assertEquals("Yara", search().getText());
            assertEquals("1 of 1 saved tournaments", count());
            assertFalse(node("saved-tournaments-warning").isVisible());
        });
    }

    @Test void reducedMotionKeepsCardsVisibleAndPlayerSymbolsFollowSettings() throws Exception {
        LoadResult a = entry("Yara", GameDifficulty.EASY, false);
        open(List.of(a), null);
        FxSupport.fx(() -> {
            Node card = node("saved-tournament-" + a.id());
            assertEquals(1.0, card.getOpacity(), .0001);
            assertEquals(0.0, card.getTranslateY(), .0001);
            PlayerSymbols.setEnabled(scene, true);
            assertEquals(2, FxSupport.find(card,
                    n -> n.getStyleClass().contains("player-symbol") && n.isVisible()).size());
            assertNotNull(((Button) node("resume-tournament-" + a.id())).getAccessibleText());
        });
    }
}
