package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistoryController;
import Model.AchievementService;
import Model.AchievementService.PlayerAchievements;
import Model.GameDifficulty;
import Model.GameHistoryRecord;
import Model.GameHistoryRepository;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;

/**
 * Trophy Room and searchable player selector UI regression tests.
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 * All JavaFX operations run on the FX Application Thread.
 * Search tests dispatch key events directly; no OS keyboard robot is used.
 */
public class TrophyRoomUiTest {

    @TempDir Path tempDir;

    @BeforeAll
    static void init() throws Exception {
        FxSupport.init();
    }

    private static GameHistoryRecord game(long id, GameDifficulty difficulty,
                                           String... names) {
        return new GameHistoryRecord(id, difficulty,
                LocalDateTime.of(2026, 12, 1, 10, 0).plusMinutes(id),
                List.of(names), Duration.ofMinutes(10));
    }

    private static List<PlayerAchievements> profiles() {
        return AchievementService.calculate(List.of(
                game(1, GameDifficulty.EASY, "Yara", "Nay"),
                game(2, GameDifficulty.MEDIUM, "Dania", "Yara", "Marwa"),
                game(3, GameDifficulty.HARD, "Yara", "Nay"),
                game(4, GameDifficulty.EASY, "Yara Ahmad", "Sara"),
                game(5, GameDifficulty.EASY, "Maryara", "Yasmin"),
                game(6, GameDifficulty.EASY, "يارا", "נאי")));
    }

    private static TrophyRoomView view() throws Exception {
        return FxSupport.fx(() -> {
            TrophyRoomView v = new TrophyRoomView();
            v.setProfiles(profiles());
            return v;
        });
    }

    private static Node node(Node root, String id) {
        var found = FxSupport.find(root, n -> id.equals(n.getId()));
        if (!found.isEmpty()) return found.get(0);
        // ScrollPane content may not be attached before CSS/layout.
        for (Node n : FxSupport.find(root, candidate -> candidate instanceof ScrollPane)) {
            var content = ((ScrollPane) n).getContent();
            if (content != null) {
                var inside = FxSupport.find(content, candidate -> id.equals(candidate.getId()));
                if (!inside.isEmpty()) return inside.get(0);
            }
        }
        throw new AssertionError("Missing node: " + id);
    }

    private static String text(Node root, String id) {
        return ((Label) node(root, id)).getText();
    }

    private static List<String> names(TrophyRoomView v) {
        return v.getPlayerSelector().getItems().stream()
                .map(PlayerAchievements::name).toList();
    }

    private static void drain() throws Exception {
        // Separate FX calls let scheduled runLater filtering and restoration finish.
        FxSupport.fx(() -> {});
        FxSupport.fx(() -> {});
    }

    private static void type(TrophyRoomView v, String query) throws Exception {
        FxSupport.fx(() -> { v.getPlayerSelector().getEditor().setText(query); });
        drain();
    }

    private static void pressOnFx(TrophyRoomView v, KeyCode key) {
        Event.fireEvent(v.getPlayerSelector(), new KeyEvent(KeyEvent.KEY_PRESSED,
                "", "", key, false, false, false, false));
    }

    private static void press(TrophyRoomView v, KeyCode key) throws Exception {
        FxSupport.fx(() -> { pressOnFx(v, key); });
        drain();
    }

    private static void assertMatches(TrophyRoomView v, String... expected) throws Exception {
        FxSupport.fx(() -> assertEquals(List.of(expected), names(v)));
    }

    private static void assertDisplayed(TrophyRoomView v, String expected) throws Exception {
        FxSupport.fx(() -> assertEquals(expected, text(v.getRoot(), "tr-name")));
    }

    // TRUI-01: All displayed numbers and unlocked cards match the model.
    @Test
    void trui01DefaultDashboardAndTrophies() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            Node root = v.getRoot();
            assertEquals("Yara", text(root, "tr-name"));
            assertEquals("400 XP", text(root, "tr-xp"));
            assertEquals("Level 2 · Ludo Beginner", text(root, "tr-level"));
            assertEquals("100 XP until Level 3", text(root, "tr-next-level"));
            assertEquals("3 / 9", text(root, "tr-unlocked"));
            assertEquals("1", text(root, "tr-current-streak"));
            assertEquals("1", text(root, "tr-best-streak"));
            assertEquals(0.6, ((ProgressBar) node(root, "tr-xp-bar")).getProgress(), 0.0001);
            assertEquals(9, ((TilePane) node(root, "tr-trophies")).getChildren().size());
            for (String id : List.of("first-victory", "rising-star", "hard-mode-hero")) {
                assertEquals("UNLOCKED", text(root, "tr-status-" + id));
                assertTrue(node(root, "tr-card-" + id).getStyleClass().contains("tr-unlocked"));
                assertEquals(1.0, ((ProgressBar) node(root, "tr-progress-" + id)).getProgress(), 0.0001);
            }
            assertEquals("LOCKED", text(root, "tr-status-champion"));
            assertEquals(0.2, ((ProgressBar) node(root, "tr-progress-champion")).getProgress(), 0.0001);
        });
    }

    // TRUI-02: Switching profiles also replaces old achievement data.
    @Test
    void trui02PlayerWithoutWins() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            v.selectPlayer("Nay");
            Node root = v.getRoot();
            assertEquals("Nay", text(root, "tr-name"));
            assertEquals("100 XP", text(root, "tr-xp"));
            assertEquals("0 / 9", text(root, "tr-unlocked"));
            assertEquals("0", text(root, "tr-best-streak"));
            assertEquals("LOCKED", text(root, "tr-status-first-victory"));
            assertEquals(0.0, ((ProgressBar) node(root, "tr-progress-first-victory")).getProgress());
        });
    }

    // TRUI-03: Empty and error states clear previous cards and recover.
    @Test
    void trui03EmptyErrorAndRecovery() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            v.setProfiles(List.of());
            assertTrue(v.getPlayerSelector().isDisable());
            assertNull(v.getPlayerSelector().getValue());
            assertTrue(node(v.getRoot(), "tr-empty").isVisible());
            assertFalse(node(v.getRoot(), "tr-scroll").isVisible());
            assertTrue(((TilePane) node(v.getRoot(), "tr-trophies")).getChildren().isEmpty());
            v.showError("Test error");
            assertFalse(FxSupport.find(v.getRoot(), n -> n instanceof Label l
                    && "Test error".equals(l.getText())).isEmpty());
            v.setProfiles(profiles());
            assertFalse(v.getPlayerSelector().isDisable());
            assertEquals("Yara", text(v.getRoot(), "tr-name"));
        });
    }

    // TRUI-04: Repeated selection and resize preserve the correct nine cards.
    @Test
    void trui04RapidSelectionAndResize() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            Scene scene = new Scene(v.getRoot(), 1280, 720);
            for (int i = 0; i < 10; i++) {
                v.selectPlayer("Nay");
                v.selectPlayer("Yara");
            }
            Region root = (Region) scene.getRoot();
            for (int[] size : new int[][] {{1280, 720}, {850, 600}, {1280, 720}}) {
                root.resize(size[0], size[1]);
                root.applyCss();
                root.layout();
                assertEquals("Yara", text(root, "tr-name"));
                assertEquals(9, ((TilePane) node(root, "tr-trophies")).getChildren().size());
                assertTrue(node(root, "tr-scroll").getBoundsInParent().getWidth() > 0);
                assertTrue(node(root, "tr-scroll").getBoundsInParent().getHeight() > 0);
            }
        });
    }

    // TRUI-05: Actual controller navigation, data loading and read-only CSV.
    @Test
    void trui05HistoryNavigationAndDetachedButtons() throws Exception {
        Path file = tempDir.resolve("history.csv");
        var repo = new GameHistoryRepository(file);
        repo.save(new GameResult(List.of(new PlayerEntry("Yara", PlayerColor.RED),
                new PlayerEntry("Nay", PlayerColor.BLUE)), GameDifficulty.HARD,
                Duration.ofMinutes(1), Instant.parse("2026-12-10T10:00:00Z")));
        byte[] original = Files.readAllBytes(file);
        FxSupport.fx(() -> {
            GameHistoryView history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            Scene scene = new Scene(history.getRoot(), 1280, 720);
            for (int i = 0; i < 3; i++) {
                history.getAchievementsButton().fire();
                var trophyRoom = scene.getRoot();
                assertEquals("trophy-room-screen", trophyRoom.getId());
                assertEquals("200 XP", text(trophyRoom, "tr-xp"));
                history.getAchievementsButton().fire();
                assertSame(trophyRoom, scene.getRoot());
                var back = FxSupport.button(trophyRoom, "Back to History");
                back.fire();
                assertSame(history.getRoot(), scene.getRoot());
                back.fire();
                assertSame(history.getRoot(), scene.getRoot());
            }
            history.getStatisticsButton().fire();
            assertEquals("player-statistics-screen", scene.getRoot().getId());
            FxSupport.button(scene.getRoot(), "Back to History").fire();
            history.getLeaderboardButton().fire();
            assertEquals("leaderboard-screen", scene.getRoot().getId());
        });
        assertArrayEquals(original, Files.readAllBytes(file));
    }

    // TRUI-06: Missing/corrupt CSV handled safely without overwriting data.
    @Test
    void trui06MissingAndCorruptHistory() throws Exception {
        Path file = tempDir.resolve("broken.csv");
        var repo = new GameHistoryRepository(file);
        FxSupport.fx(() -> {
            GameHistoryView history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            Scene scene = new Scene(history.getRoot(), 1280, 720);
            history.getAchievementsButton().fire();
            assertEquals("trophy-room-screen", scene.getRoot().getId());
            assertTrue(node(scene.getRoot(), "tr-empty").isVisible());
            FxSupport.button(scene.getRoot(), "Back to History").fire();
            assertSame(history.getRoot(), scene.getRoot());
        });
        assertFalse(Files.exists(file));
        Files.writeString(file, "invalid,header");
        FxSupport.fx(() -> {
            GameHistoryView history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            Scene scene = new Scene(history.getRoot(), 1280, 720);
            history.getAchievementsButton().fire();
            assertEquals("trophy-room-screen", scene.getRoot().getId());
            assertTrue(node(scene.getRoot(), "tr-empty").isVisible());
            assertFalse(FxSupport.find(scene.getRoot(), n -> n instanceof Label l
                    && "Unable to load achievements. Check the history file.".equals(l.getText())).isEmpty());
            FxSupport.button(scene.getRoot(), "Back to History").fire();
            assertSame(history.getRoot(), scene.getRoot());
        });
        assertEquals("invalid,header", Files.readString(file));
    }

    // SEARCH01: Exact name is first, before prefix and substring matches.
    @Test
    void search01ExactNameAndOrdering() throws Exception {
        TrophyRoomView v = view();
        type(v, "Dania");
        assertMatches(v, "Dania");
        press(v, KeyCode.ESCAPE);
        type(v, "yara");
        assertMatches(v, "Yara", "Yara Ahmad", "Maryara");
        assertDisplayed(v, "Yara");
    }

    // SEARCH02: Prefix matches precede substring matches, sorted by name.
    @Test
    void search02PartialName() throws Exception {
        TrophyRoomView v = view();
        type(v, "ya");
        assertMatches(v, "Yara", "Yara Ahmad", "Yasmin", "Maryara");
        FxSupport.fx(() -> assertEquals("4 of " + profiles().size() + " players",
                text(v.getRoot(), "tr-search-feedback")));
    }

    // SEARCH03
    @Test
    void search03CaseInsensitive() throws Exception {
        TrophyRoomView v = view();
        type(v, "dAnIA");
        assertMatches(v, "Dania");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "Dania");
    }

    // SEARCH04
    @Test
    void search04Whitespace() throws Exception {
        TrophyRoomView v = view();
        type(v, "  NAY  ");
        assertMatches(v, "Nay");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "Nay");
    }

    // SEARCH05: Invalid query must not clear the current dashboard.
    @Test
    void search05NoMatchingPlayers() throws Exception {
        TrophyRoomView v = view();
        type(v, "not-a-player-xyz");
        assertMatches(v);
        press(v, KeyCode.ENTER);
        FxSupport.fx(() -> {
            assertEquals("No matching players", text(v.getRoot(), "tr-search-feedback"));
            assertEquals("Yara", text(v.getRoot(), "tr-name"));
            assertEquals("400 XP", text(v.getRoot(), "tr-xp"));
            assertEquals(9, ((TilePane) node(v.getRoot(), "tr-trophies")).getChildren().size());
        });
    }

    // SEARCH06: Clearing typed text restores all candidates.
    @Test
    void search06ClearQueryRestoresAllCandidates() throws Exception {
        TrophyRoomView v = view();
        type(v, "dania");
        assertMatches(v, "Dania");
        type(v, "");
        FxSupport.fx(() -> {
            assertEquals(profiles().size(), names(v).size());
            assertEquals(profiles().stream().map(PlayerAchievements::name).sorted().toList(),
                    names(v).stream().sorted().toList());
            assertEquals("Yara", text(v.getRoot(), "tr-name"));
        });
    }

    // SEARCH07: Selecting a candidate updates the dashboard; refresh retains selection.
    @Test
    void search07SelectionAndRefresh() throws Exception {
        TrophyRoomView v = view();
        type(v, "nay");
        FxSupport.fx(() -> { v.getPlayerSelector().getSelectionModel().select(0); });
        drain();
        assertDisplayed(v, "Nay");
        FxSupport.fx(() -> {
            assertEquals(profiles().size(), names(v).size());
            assertEquals("100 XP", text(v.getRoot(), "tr-xp"));
            v.setProfiles(profiles());
            assertEquals("Nay", v.getPlayerSelector().getValue().name());
            assertEquals("Nay", text(v.getRoot(), "tr-name"));
        });
    }

    // SEARCH08: Only the newest queued query may update the results.
    @Test
    void search08RapidTyping() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            var editor = v.getPlayerSelector().getEditor();
            editor.setText("d");
            editor.setText("da");
            editor.setText("no match");
            editor.setText("marw");
        });
        drain();
        assertMatches(v, "Marwa");
        assertDisplayed(v, "Yara");
    }

    // SEARCH09: Escape cancels even before the deferred filtering executes.
    @Test
    void search09EscapeCancelsPendingSearch() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            v.getPlayerSelector().getEditor().setText("dania");
            pressOnFx(v, KeyCode.ESCAPE);
        });
        drain();
        FxSupport.fx(() -> {
            assertEquals(profiles().size(), names(v).size());
            assertEquals("Yara", v.getPlayerSelector().getEditor().getText());
            assertEquals("Yara", v.getPlayerSelector().getValue().name());
        });
        assertDisplayed(v, "Yara");
    }

    // SEARCH10
    @Test
    void search10ArabicAndHebrewNames() throws Exception {
        TrophyRoomView v = view();
        type(v, "يار");
        assertMatches(v, "يارا");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "يارا");
        type(v, "נא");
        assertMatches(v, "נאי");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "נאי");
    }

    // SEARCH11: 1,000 real model-generated profiles, no arbitrary timing threshold.
    @Test
    void search11OneThousandPlayers() throws Exception {
        List<GameHistoryRecord> history = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            history.add(game(i + 1, GameDifficulty.EASY,
                    String.format(java.util.Locale.ROOT, "Player%04d", 2 * i),
                    String.format(java.util.Locale.ROOT, "Player%04d", 2 * i + 1)));
        }
        var all = AchievementService.calculate(history);
        assertEquals(1000, all.size());
        TrophyRoomView v = FxSupport.fx(() -> {
            TrophyRoomView result = new TrophyRoomView();
            result.setProfiles(all);
            return result;
        });
        type(v, "player099");
        FxSupport.fx(() -> {
            assertEquals(10, names(v).size());
            assertEquals("Player0990", names(v).get(0));
            assertEquals("Player0999", names(v).get(9));
            assertEquals("10 of 1000 players", text(v.getRoot(), "tr-search-feedback"));
        });
        type(v, "player0999");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "Player0999");
        FxSupport.fx(() -> assertEquals(1000, names(v).size()));
    }

    // SEARCH12: Detaching the screen invalidates deferred filtering.
    @Test
    void search12LeavingScreenCancelsPendingSearch() throws Exception {
        TrophyRoomView v = view();
        FxSupport.fx(() -> {
            Scene scene = new Scene(v.getRoot(), 1280, 720);
            v.getPlayerSelector().getEditor().setText("dania");
            scene.setRoot(new StackPane());
        });
        drain();
        FxSupport.fx(() -> {
            assertNull(v.getRoot().getScene());
            assertEquals(profiles().size(), names(v).size());
            assertEquals("Yara", v.getPlayerSelector().getEditor().getText());
            assertFalse(v.getPlayerSelector().isShowing());
        });
    }

    // SEARCH13: Returning to the committed name must not leave stale results.
    @Test
    void search13ReturnToCurrentPlayerName() throws Exception {
        TrophyRoomView v = view();
        type(v, "no such name");
        assertMatches(v);
        type(v, "Yara");
        assertMatches(v, "Yara", "Yara Ahmad", "Maryara");
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "Yara");
        FxSupport.fx(() -> assertEquals(profiles().size(), names(v).size()));
    }

    // SEARCH14: Highlighting does not commit; Enter selects the highlighted item.
    @Test
    void search14ArrowKeysAndEnter() throws Exception {
        TrophyRoomView v = view();
        type(v, "ya");
        press(v, KeyCode.DOWN);
        press(v, KeyCode.DOWN);
        press(v, KeyCode.DOWN);
        press(v, KeyCode.UP);
        assertDisplayed(v, "Yara");
        FxSupport.fx(() -> assertTrue(text(v.getRoot(), "tr-search-feedback").endsWith("Yara Ahmad")));
        press(v, KeyCode.ENTER);
        assertDisplayed(v, "Yara Ahmad");
        FxSupport.fx(() -> assertEquals(profiles().size(), names(v).size()));
    }
}
